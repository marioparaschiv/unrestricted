package me.youded.unrestricted;

import me.youded.unrestricted.transformer.UnrestrictedTransformer;
import net.weavemc.api.ModInitializer;
import org.jetbrains.annotations.NotNull;

import java.lang.instrument.Instrumentation;

public class UnrestrictedMod implements ModInitializer {
    @Override
    public void preInit(@NotNull Instrumentation instrumentation) {
        System.out.println("[unrestricted] preInit: registering transformer");
        instrumentation.addTransformer(new UnrestrictedTransformer());
    }

    @Override
    public void init() {
        System.out.println("[unrestricted] init");
    }
}
