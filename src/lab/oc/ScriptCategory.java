package lab.oc;

import java.lang.annotation.*;

/** Declares what kind of plug-in a class is, so the engine knows how to call it. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ScriptCategory { EnumScriptCategory[] value(); }
