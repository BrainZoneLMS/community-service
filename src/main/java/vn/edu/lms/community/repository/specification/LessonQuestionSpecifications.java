package vn.edu.lms.community.repository.specification;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import vn.edu.lms.community.domain.entity.LessonQuestion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class LessonQuestionSpecifications {

    private LessonQuestionSpecifications() {}

    /**
     * Build dynamic JPA Specification for lesson Q&A thread filtering without passing untyped NULL parameters.
     */
    public static Specification<LessonQuestion> filterLessonThreads(
            UUID lessonId,
            Boolean isResolved,
            String keyword
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get("lessonId"), lessonId));
            predicates.add(cb.isFalse(root.get("isDeleted")));

            if (isResolved != null) {
                predicates.add(cb.equal(root.get("isResolved"), isResolved));
            }

            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                Predicate titleLike = cb.like(cb.lower(root.get("title")), pattern);
                Predicate contentLike = cb.like(cb.lower(root.get("content")), pattern);
                predicates.add(cb.or(titleLike, contentLike));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
