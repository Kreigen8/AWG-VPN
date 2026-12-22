package ru.routevpn.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Keep only known event identifiers and local timestamps. No free-form messages or identifiers. */
final class ConnectionHistory {
    static final int LIMIT = 80;
    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences("routevpn_events", Context.MODE_PRIVATE);
    }

    static synchronized void add(Context context, String kind) {
        if (label(kind) == null) return;
        SharedPreferences prefs = store(context);
        String old = prefs.getString("recent", "");
        long now = System.currentTimeMillis();
        StringBuilder next = new StringBuilder().append(now).append(' ').append(kind);
        int count = 1;
        for (String line : old.split("\n")) {
            if (line.isEmpty()) continue;
            if (count == 1 && line.endsWith(" " + kind)) {
                // Screen-on and unlock usually arrive together. Suppress repetitive background checks.
                try {
                    long age = now - Long.parseLong(line.substring(0, line.indexOf(' ')));
                    if (age >= 0 && age < (kind.equals("bound_dns_probe_FAILURE") ? 1000 : 30_000)) return;
                } catch (IllegalArgumentException ignored) { continue; }
            }
            next.append('\n').append(line);
            if (++count == LIMIT) break;
        }
        prefs.edit().putString("recent", next.toString()).apply();
    }

    static synchronized String read(Context context) {
        SimpleDateFormat date = new SimpleDateFormat("dd.MM  HH:mm:ss", Locale.getDefault());
        StringBuilder result = new StringBuilder();
        for (String line : store(context).getString("recent", "").split("\n")) {
            int split = line.indexOf(' ');
            if (split <= 0) continue;
            String message = label(line.substring(split + 1));
            if (message == null) continue;
            try {
                String time = date.format(new Date(Long.parseLong(line.substring(0, split))));
                if (result.length() > 0) result.append("\n\n");
                result.append(time).append('\n').append(message);
            } catch (IllegalArgumentException ignored) { }
        }
        return result.toString();
    }

    static synchronized void clear(Context context) {
        store(context).edit().remove("recent").apply();
    }

    private static String label(String kind) {
        switch (kind) {
            case "manual_connect": return "Подключение вручную";
            case "restore": return "Автоматический запуск VPN";
            case "tunnel_up": return "Туннель создан";
            case "first_handshake": return "Сервер ответил";
            case "traffic_resumed": return "Обмен данными восстановлен";
            case "device_awake": return "Телефон вышел из сна";
            case "physical_network_lost": return "Потеря сети";
            case "physical_network_changed": return "Сеть изменилась";
            case "network_wifi": return "Подключение по Wi-Fi";
            case "network_cellular": return "Подключение по мобильной сети";
            case "network_ethernet": return "Подключение по Ethernet";
            case "path_check": return "Проверка связи после смены сети";
            case "bound_dns_probe_FAILURE": return "Тайм-аут DNS внутри VPN";
            case "bound_dns_probe_SUCCESS": return "DNS внутри VPN ответил";
            case "bound_dns_probe_UNAVAILABLE": return "Проверка DNS недоступна";
            case "UNAVAILABLE_NO_ROUTED_DNS": return "В конфиге нет DNS с маршрутом через VPN";
            case "UNAVAILABLE_NO_OWN_VPN": return "Android не предоставил сеть VPN для проверки";
            case "watchdog_reconnect": return "Три проверки без ответа. Перезапуск туннеля";
            case "watchdog_limited": return "Повторный перезапуск отложен";
            case "startup_retry": return "Не удалось подключиться. Запланирована повторная попытка";
            case "connection_error": return "Ошибка подключения";
            case "system_disconnect": return "Android отключил VPN";
            case "manual_disconnect": return "Отключение вручную";
            case "external_connect": return "Подключение по внешней команде";
            case "external_disconnect": return "Отключение по внешней команде";
            case "external_connect_rejected":
            case "external_connect_rejected_missing_profile":
            case "external_connect_rejected_invalid_profile":
            case "external_connect_rejected_storage":
            case "external_disconnect_ignored_other_profile":
            case "external_command_rejected_disabled": return "Внешняя команда отклонена";
            default: return null;
        }
    }

    private ConnectionHistory() {}
}
