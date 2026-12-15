package com.depottextile.caisse.cash;

import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import javafx.beans.property.StringProperty;
import javafx.scene.control.TextField;

public final class CashView {

    private CashView() {
    }

    public static DialogView putIn(CashViewModel model, Runnable cancel) {
        return movement("cash.put-in", model).cancel("dialog.cancel", cancel).confirm("dialog.save", model::putIn);
    }

    public static DialogView takeOut(CashViewModel model, Runnable cancel) {
        return movement("cash.take-out", model).cancel("dialog.cancel", cancel).confirm("dialog.save", model::takeOut);
    }

    public static DialogView closing(CashViewModel model, Runnable cancel) {
        return new DialogView("cash.close", FormView.soft("cash.close.hint"),
                FormView.labelled("cash.counted", field(model.countedProperty())))
                .cancel("dialog.cancel", cancel).confirm("cash.close", model::close);
    }

    private static DialogView movement(String title, CashViewModel model) {
        return new DialogView(title, FormView.labelled("cash.amount", field(model.amountProperty())),
                FormView.labelled("cash.reason", field(model.reasonProperty())));
    }

    private static TextField field(StringProperty value) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(value);
        return field;
    }
}
