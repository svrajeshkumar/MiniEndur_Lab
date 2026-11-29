package lab.openjvs;

/** What the engine hands your script: an argument table (argt) and a return table (returnt). */
public interface IContainerContext {
    Table getArgumentsTable();
    Table getReturnTable();
}
