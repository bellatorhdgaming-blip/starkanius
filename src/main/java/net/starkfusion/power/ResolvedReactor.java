package net.starkfusion.power;

import net.starkfusion.component.ArcReactorData;
import net.starkfusion.logic.ReactorTier;

public record ResolvedReactor(ReactorSource source, ArcReactorData data) {
    public static final ResolvedReactor NONE = new ResolvedReactor(ReactorSource.NONE, new ArcReactorData(ReactorTier.NONE, 0));
}
