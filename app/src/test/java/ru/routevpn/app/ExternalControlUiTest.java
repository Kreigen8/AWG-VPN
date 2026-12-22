package ru.routevpn.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 35, qualifiers = "w393dp-h873dp-mdpi", shadows = ProfileUpgradeTest.PosixRenameShadow.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class ExternalControlUiTest {
    @Before public void setup() {
        RuntimeEnvironment.getApplication().getSharedPreferences("routevpn_updates", Context.MODE_PRIVATE)
                .edit().putBoolean("auto_check", false).commit();
    }
    @Test public void checkboxDefaultsOffPersistsAndRendersBothStates() throws Exception {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume().visible()) {
            MainActivity screen = controller.get(); View root = screen.findViewById(android.R.id.content);
            CheckBox checkbox = root.findViewWithTag("external_control"); assertNotNull(checkbox); assertFalse(checkbox.isChecked());
            draw(root, checkbox, 393, 873, "external-control-off.png");
            checkbox.performClick(); assertTrue(new ConnectionPreferences(screen).externalControl());
            draw(root, checkbox, 393, 873, "external-control-on.png");
        }
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume().visible()) {
            CheckBox checkbox = controller.get().findViewById(android.R.id.content).findViewWithTag("external_control");
            assertTrue(checkbox.isChecked()); checkbox.performClick(); assertFalse(new ConnectionPreferences(controller.get()).externalControl());
        }
    }
    @Test public void historyIsBoundedAndOnlyUsesKnownEvents() {
        Context context = RuntimeEnvironment.getApplication();
        ConnectionHistory.clear(context);
        ConnectionHistory.add(context, "PrivateKey=secret");
        assertEquals("", ConnectionHistory.read(context));
        for (int i = 0; i < 50; i++) {
            ConnectionHistory.add(context, "network_wifi");
            ConnectionHistory.add(context, "network_cellular");
        }
        String text = ConnectionHistory.read(context);
        assertEquals(ConnectionHistory.LIMIT, text.split("\n\n").length);
        assertTrue(text.contains("Wi-Fi"));
        ConnectionHistory.clear(context);
        assertEquals("", ConnectionHistory.read(context));
    }

    @Test public void dashboardShowsIndependentModeCountsAndLiveRates() throws Exception {
        RouteVpnService.State saved = RouteVpnService.snapshot();
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume().visible()) {
            MainActivity screen = controller.get();
            View root = screen.findViewById(android.R.id.content);
            Profile profile = ConnectionServiceTest.profile();
            profile.mode = Profile.EXCEPT_SELECTED;
            profile.directPackages.add("org.example.bank");
            profile.vpnPackages.add("org.example.video");
            profile.vpnPackages.add("org.example.music");
            java.util.List<Profile> profiles = org.robolectric.util.ReflectionHelpers.getField(screen, "profiles");
            profiles.add(profile);
            org.robolectric.util.ReflectionHelpers.setField(screen, "selectedId", profile.id);
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(screen, "render");
            android.widget.TextView vpn = root.findViewWithTag("Только выбранные через VPN");
            android.widget.TextView direct = root.findViewWithTag("Выбранные напрямую");
            assertTrue(vpn.getText().toString().endsWith("2")); assertTrue(direct.getText().toString().endsWith("1"));
            assertTrue(direct.isSelected()); assertFalse(vpn.isSelected());
            draw(root, (View) vpn.getParent(), 393, 873, "routing-lists.png");
            ProfileStore store = new ProfileStore(screen) {
                @Override protected javax.crypto.SecretKey encryptionKey(boolean create) {
                    return new javax.crypto.spec.SecretKeySpec(new byte[32], "AES");
                }
            };
            org.robolectric.util.ReflectionHelpers.setField(screen, "store", store);
            View picker = org.robolectric.util.ReflectionHelpers.getField(screen, "appButton");
            picker.performClick();
            android.app.Dialog apps = org.robolectric.util.ReflectionHelpers.getField(screen, "appsDialog");
            View dialogRoot = apps.getWindow().getDecorView();
            clickText(dialogRoot, "Снять выбор");
            clickText(dialogRoot, "Сохранить выбор");
            assertEquals(2, store.load().get(0).vpnPackages.size());
            assertTrue(store.load().get(0).directPackages.isEmpty());
            assertTrue(direct.getText().toString().endsWith("0"));
            vpn.performClick();
            assertTrue(vpn.isSelected());
            assertTrue(vpn.getText().toString().endsWith("2"));
            assertEquals(Profile.ONLY_SELECTED, store.load().get(0).mode);
            assertEquals(profile.vpnPackages, store.load().get(0).packages());
            direct.performClick();
            assertTrue(store.load().get(0).directPackages.isEmpty());
            RouteVpnService.State active = new RouteVpnService.State("CONNECTED", profile.id, "VPN подключён",
                    50000000, 2360000, System.currentTimeMillis() / 1000 - 20, 3145728, 153600);
            org.robolectric.util.ReflectionHelpers.setStaticField(RouteVpnService.class, "latest", active);
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(screen, "render");
            android.widget.TextView rate = root.findViewWithTag("download_rate");
            assertEquals(View.VISIBLE, ((View) rate.getParent()).getVisibility());
            assertTrue(rate.getText().toString().contains("3.0 МБ/с"));
            draw(root, null, 393, 873, "live-traffic.png");
            ConnectionHistory.add(screen, "network_wifi");
            root.findViewWithTag("connection_history").performClick();
            android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(Shadows.shadowOf(dialog).getMessage().toString().contains("Wi-Fi"));
            dialog.dismiss();
        } finally {
            org.robolectric.util.ReflectionHelpers.setStaticField(RouteVpnService.class, "latest", saved);
        }
    }

    @Test public void exportedLauncherDoesNotHonorOldUnauthenticatedConnectExtra() {
        Intent forged = new Intent().putExtra("tile_connect", true);
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class, forged).create().start().resume().visible()) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertNull(Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
            assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
            assertFalse(new ConnectionPreferences(controller.get()).wanted());
        }
    }
    @Test public void settingFitsLandscape() throws Exception {
        RuntimeEnvironment.setQualifiers("w873dp-h393dp-land-mdpi");
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume().visible()) {
            View root = controller.get().findViewById(android.R.id.content);
            CheckBox checkbox = root.findViewWithTag("external_control");
            draw(root, checkbox, 873, 393, "external-control-landscape.png");
            assertTrue(checkbox.getHeight() >= 48); assertTrue(checkbox.getLayout().getLineEnd(checkbox.getLineCount() - 1) >= checkbox.getText().length());
        }
    }
    private void clickText(View root, String text) {
        java.util.ArrayList<View> matches = new java.util.ArrayList<>();
        root.findViewsWithText(matches, text, View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, matches.size());
        matches.get(0).performClick();
    }
    private void draw(View root, View checkbox, int width, int height, String name) throws Exception {
        root.setLayerType(View.LAYER_TYPE_SOFTWARE, null); root.forceLayout(); root.invalidate(); if (checkbox != null) checkbox.jumpDrawablesToCurrentState();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        View anchor = checkbox == null ? root.findViewWithTag("external_control") : checkbox;
        View parent = (View) anchor.getParent();
        ((ScrollView) parent.getParent()).scrollTo(0, checkbox == null ? 0 : Math.max(0, checkbox.getTop() - 110));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            root.draw(new Canvas(bitmap)); File directory = new File("build/ui-previews"); assertTrue(directory.isDirectory() || directory.mkdirs());
            try (FileOutputStream stream = new FileOutputStream(new File(directory, name))) { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)); }
        } finally { bitmap.recycle(); }
    }
}
