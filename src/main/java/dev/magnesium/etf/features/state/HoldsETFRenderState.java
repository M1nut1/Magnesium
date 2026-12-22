package dev.magnesium.etf.features.state;

import dev.magnesium.etf.utils.ETFEntity;

public interface HoldsETFRenderState {
    ETFEntityRenderState etf$getState();
    void etf$initState(ETFEntity entity);
}