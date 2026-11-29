package lab.oc;

/** The Context passed into a script is a Session plus run-specific information. */
public class Context extends Session {
    private final String scriptName;
    public Context(String scriptName) { this.scriptName = scriptName; }
    public String getScriptName() { return scriptName; }
}
