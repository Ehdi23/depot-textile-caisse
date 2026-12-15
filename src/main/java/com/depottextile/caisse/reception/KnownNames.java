package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Session;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** Brands and categories typed during a reception: a name seen for the first time is created once. */
public class KnownNames {

    private final Map<String, Named> known = new ConcurrentHashMap<>();
    private final CatalogApi catalog;
    private final Session session;
    private BiConsumer<NameKind, Named> created = (kind, named) -> { };

    public KnownNames(CatalogApi catalog, Session session) {
        this.catalog = catalog;
        this.session = session;
    }

    public void whenCreated(BiConsumer<NameKind, Named> action) {
        created = action;
    }

    public List<Named> read(NameKind kind) {
        List<Named> found = catalog.names(session, kind);
        found.forEach(named -> known.put(key(kind, named.name()), named));
        return found;
    }

    public UUID idOf(NameKind kind, String name) {
        Named found = known.get(key(kind, name));
        if (found == null) {
            Named made = catalog.addName(session, kind, name.trim());
            known.put(key(kind, name), made);
            created.accept(kind, made);
            return made.id();
        }
        return found.id();
    }

    public UUID idOrNothing(NameKind kind, String name) {
        return name.isBlank() ? null : idOf(kind, name);
    }

    private static String key(NameKind kind, String name) {
        return kind + ":" + name.trim().toLowerCase(Locale.ROOT);
    }
}
