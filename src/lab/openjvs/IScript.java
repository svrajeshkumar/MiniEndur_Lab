package lab.openjvs;

/** Entry point of every OpenJVS-style script in this lab. */
public interface IScript {
    void execute(IContainerContext context) throws OException;
}
