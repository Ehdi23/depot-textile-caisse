package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Article;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.scanner.ScanDesk;
import java.util.ArrayDeque;
import java.util.Deque;

public final class SaleDesk implements ScanDesk {

    private final DepotApi api;
    private final Session session;
    private final SaleViewModel sale;
    private final Deque<String> waiting = new ArrayDeque<>();

    public SaleDesk(DepotApi api, Session session, SaleViewModel sale) {
        this.api = api;
        this.session = session;
        this.sale = sale;
        sale.busyProperty().addListener((property, was, busy) -> takeTheNext());
    }

    @Override
    public String describe(String code) {
        Article article = api.article(session, code);
        if (article.productName() == null || article.salePrice() == null) {
            throw new ApiException(Texts.get("error.server.unexpected"));
        }
        return nameOf(article) + "\n" + Money.format(article.salePrice());
    }

    @Override
    public void scan(String code) {
        waiting.add(code);
        takeTheNext();
    }

    private void takeTheNext() {
        if (!sale.busyProperty().get() && !waiting.isEmpty()) {
            sale.scanned(waiting.poll());
        }
    }

    private static String nameOf(Article article) {
        if (article.size() == null && article.colour() == null) {
            return article.productName();
        }
        return article.productName() + " - "
                + Texts.get("sale.line.variant", orDash(article.size()), orDash(article.colour()));
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}
