package exceptions;

public class DetachedHeadException extends VcsException {

    public DetachedHeadException() {
        super("Cannot commit while HEAD is detached.");
    }
}