package com.depottextile.caisse.ui;

import javafx.beans.value.ObservableBooleanValue;

public record ShellView(OverlayView overlay, ToastsView toasts, ObservableBooleanValue serverReachable) {
}
