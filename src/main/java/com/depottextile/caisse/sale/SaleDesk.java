package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.Article;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.scanner.ScanDesk;

public final class SaleDesk implements ScanDesk {

    private final DepotApi api;
    private final Session session;
    private final SaleViewModel sale;

    public SaleDesk(DepotApi api, Session session, SaleViewModel sale) {
        this.api = api;
        this.session = session;
        this.sale = sale;
    }

    @Override
    public String describe(String code) {
        Article article = api.article(session, code);
        return nameOf(article) + "\n" + Money.format(article.salePrice());
    }

    @Override
    public void scan(String code) {
        sale.scanned(code);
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
