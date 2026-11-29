package lab.openjvs;

/** Every OpenJVS-style call can throw this checked exception. */
public class OException extends Exception {
    public OException(String msg) { super(msg); }
    public OException(String msg, Throwable cause) { super(msg, cause); }
}
