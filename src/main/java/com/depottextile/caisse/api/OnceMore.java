package com.depottextile.caisse.api;

import java.util.function.Supplier;

public final class OnceMore {

    private OnceMore() {
    }

    public static <T> T ifLost(Supplier<T> call) {
        try {
            return call.get();
        } catch (ApiException refusal) {
            if (!refusal.isNoAnswer()) {
                throw refusal;
            }
            return call.get();
        }
    }
}
