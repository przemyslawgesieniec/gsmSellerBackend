package pl.gesieniec.gsmseller.common;

/** An operation that the current business state does not allow. */
public class OperationNotAllowedException extends IllegalStateException {
    public OperationNotAllowedException(String message) {
        super(message);
    }
}
