package vn.edu.lms.community.exception;

public class InvalidRatingValueException extends RuntimeException {

    private final Integer rating;

    public InvalidRatingValueException(String message) {
        super(message);
        this.rating = null;
    }

    public InvalidRatingValueException(Integer rating) {
        super(String.format("Rating value [%s] is invalid. Rating must be an integer between 1 and 5.", rating));
        this.rating = rating;
    }

    public Integer getRating() {
        return rating;
    }
}
