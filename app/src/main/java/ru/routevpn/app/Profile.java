package ru.routevpn.app;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** A locally stored tunnel profile. Never include its config in logs or error messages. */
public final class Profile {
    public static final String ALL = "ALL";
    public static final String ONLY_SELECTED = "ONLY_SELECTED";
    public static final String EXCEPT_SELECTED = "EXCEPT_SELECTED";

    public String id = UUID.randomUUID().toString();
    public String name = "Мой VPN";
    public String protocol = "AmneziaWG 2.0";
    public String config = "";
    public String previousConfig = "";
    public String mode = ALL;
    final Set<String> vpnPackages = new LinkedHashSet<>();
    final Set<String> directPackages = new LinkedHashSet<>();

    Set<String> packages() {
        if (ONLY_SELECTED.equals(mode)) return vpnPackages;
        if (EXCEPT_SELECTED.equals(mode)) return directPackages;
        return java.util.Collections.emptySet();
    }

    public Profile() {}

    public Profile copy() {
        Profile result = new Profile();
        result.id = id;
        result.name = name;
        result.protocol = protocol;
        result.config = config;
        result.previousConfig = previousConfig;
        result.mode = mode;
        result.vpnPackages.addAll(vpnPackages);
        result.directPackages.addAll(directPackages);
        return result;
    }
}
