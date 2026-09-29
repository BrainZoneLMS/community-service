-- ============================================================================
-- COMMUNITY & ENGAGEMENT SERVICE (DES-SRV-03) — community_db
-- Flyway Migration: V1__init_community_schema.sql
-- Target Database: PostgreSQL 16
-- Principles: Database-per-service (ADR-006), 1-Review Invariant (BR-COMM-01), Outbox (ADR-002)
-- ============================================================================

-- Bật các tiện ích mở rộng bắt buộc
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. ĐÁNH GIÁ & NHẬN XÉT KHÓA HỌC (Course Reviews & Ratings)
-- ----------------------------------------------------------------------------
CREATE TABLE reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL, -- Logical FK -> course_db.courses(course_id)
    student_id UUID NOT NULL, -- Logical FK -> auth_db.users(id)
    rating SMALLINT NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment TEXT,
    is_edited BOOLEAN NOT NULL DEFAULT false,
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE reviews IS 'Đánh giá số sao và nhận xét phản hồi khóa học (BR-COMM-01)';
COMMENT ON COLUMN reviews.course_id IS 'Logical FK -> course_db.courses (Khóa học được đánh giá)';
COMMENT ON COLUMN reviews.student_id IS 'Logical FK -> auth_db.users (Học viên gửi đánh giá)';
COMMENT ON COLUMN reviews.rating IS 'Điểm đánh giá số sao (1..5)';

-- ----------------------------------------------------------------------------
-- 2. CHỦ ĐỀ CÂU HỎI THẢO LUẬN DƯỚI BÀI HỌC (Threaded Q&A Topics)
-- ----------------------------------------------------------------------------
CREATE TABLE qa_threads (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL, -- Logical FK -> course_db.courses(course_id)
    lesson_id UUID NOT NULL, -- Logical FK -> course_db.lessons(lesson_id)
    student_id UUID NOT NULL, -- Logical FK -> auth_db.users(id)
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    video_timestamp_seconds INT,
    is_pinned BOOLEAN NOT NULL DEFAULT false,
    is_resolved BOOLEAN NOT NULL DEFAULT false,
    is_edited BOOLEAN NOT NULL DEFAULT false,
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE qa_threads IS 'Chủ đề câu hỏi thảo luận theo từng bài học (BR-COMM-02)';
COMMENT ON COLUMN qa_threads.video_timestamp_seconds IS 'Mốc thời gian video bài giảng gắn kèm câu hỏi (giây)';
COMMENT ON COLUMN qa_threads.is_pinned IS 'Cờ ghim câu hỏi quan trọng lên đầu danh sách bởi Giảng viên';
COMMENT ON COLUMN qa_threads.is_resolved IS 'Cờ đánh dấu câu hỏi đã được giải quyết thỏa đáng';

-- ----------------------------------------------------------------------------
-- 3. CÂU TRẢ LỜI & PHẢN HỒI THẢO LUẬN PHÂN CẤP (Nested Q&A Answers)
-- ----------------------------------------------------------------------------
CREATE TABLE qa_answers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    thread_id UUID NOT NULL REFERENCES qa_threads(id) ON DELETE CASCADE,
    parent_id UUID REFERENCES qa_answers(id) ON DELETE CASCADE,
    author_id UUID NOT NULL, -- Logical FK -> auth_db.users(id)
    author_role VARCHAR(20) NOT NULL CHECK (author_role IN ('ROLE_STUDENT', 'ROLE_INSTRUCTOR')),
    is_instructor_answer BOOLEAN NOT NULL DEFAULT false,
    content TEXT NOT NULL,
    is_edited BOOLEAN NOT NULL DEFAULT false,
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE qa_answers IS 'Câu trả lời và phản hồi phân cấp lồng nhau trong chủ đề thảo luận';
COMMENT ON COLUMN qa_answers.thread_id IS 'Khóa ngoại nội bộ tham chiếu qa_threads(id)';
COMMENT ON COLUMN qa_answers.parent_id IS 'Khóa ngoại tự tham chiếu câu trả lời cha (NULL nếu là phản hồi cấp 1)';
COMMENT ON COLUMN qa_answers.is_instructor_answer IS 'Cờ đánh dấu câu trả lời chính thức từ Giảng viên';

-- ----------------------------------------------------------------------------
-- 4. BẢN TIN THÔNG BÁO KHÓA HỌC (Course Announcements)
-- ----------------------------------------------------------------------------
CREATE TABLE announcements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL, -- Logical FK -> course_db.courses(course_id)
    instructor_id UUID NOT NULL, -- Logical FK -> auth_db.users(id)
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    is_edited BOOLEAN NOT NULL DEFAULT false,
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE announcements IS 'Bản tin thông báo cập nhật khóa học phát đi từ Giảng viên';
COMMENT ON COLUMN announcements.course_id IS 'Logical FK -> course_db.courses(course_id)';

-- ----------------------------------------------------------------------------
-- 5. TRANSACTIONAL OUTBOX (ADR-002)
-- ----------------------------------------------------------------------------
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ
);

COMMENT ON TABLE outbox_events IS 'Transactional Outbox Pattern xuất bản Domain Events (ADR-002)';

-- ----------------------------------------------------------------------------
-- 6. IDEMPOTENT CONSUMER (ADR-001)
-- ----------------------------------------------------------------------------
CREATE TABLE consumed_events (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    producer VARCHAR(50) NOT NULL,
    consumed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE consumed_events IS 'Idempotent Consumer Pattern chống xử lý trùng lặp (ADR-001)';

-- ============================================================================
-- CHIẾN LƯỢC CHỈ MỤC TỐI ƯU (INDEXING STRATEGY)
-- ============================================================================

-- 1. Ràng buộc duy nhất Đánh giá (BR-COMM-01: Chỉ 1 đánh giá tích cực / học viên / khóa học)
CREATE UNIQUE INDEX idx_reviews_course_student_unique 
ON reviews (course_id, student_id) 
WHERE is_deleted = false;

-- 2. Chỉ mục tổng hợp Điểm sao (Composite Index for Rating Aggregation)
CREATE INDEX idx_reviews_course_rating 
ON reviews (course_id, rating) 
WHERE is_deleted = false;

-- 3. Chỉ mục phân trang Đánh giá mới nhất
CREATE INDEX idx_reviews_course_created 
ON reviews (course_id, created_at DESC) 
WHERE is_deleted = false;

-- 4. Chỉ mục danh sách Thảo luận theo Bài học (Pinned First, Newest First)
CREATE INDEX idx_qa_threads_lesson_pinned 
ON qa_threads (lesson_id, is_pinned DESC, created_at DESC) 
WHERE is_deleted = false;

-- 5. Chỉ mục cây Thảo luận lồng nhau
CREATE INDEX idx_qa_answers_thread_created 
ON qa_answers (thread_id, created_at ASC) 
WHERE is_deleted = false;

CREATE INDEX idx_qa_answers_parent 
ON qa_answers (parent_id) 
WHERE is_deleted = false AND parent_id IS NOT NULL;

-- 6. Chỉ mục quét Outbox Events chưa xử lý
CREATE INDEX idx_outbox_events_pending 
ON outbox_events (created_at ASC) 
WHERE status = 'PENDING';
