package com.depottextile.caisse.scanner;

public interface ScanDesk {

    String describe(String code);

    void scan(String code);
}
