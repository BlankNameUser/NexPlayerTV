package neel.nex.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class UpdateCheckerTest {
    @Test public void newerVersionWins() {
        assertTrue(UpdateChecker.compareVersions("v4.5.3", "4.5.2") > 0);
        assertTrue(UpdateChecker.compareVersions("4.10", "4.9") > 0);
        assertTrue(UpdateChecker.compareVersions("v5", "4.9.9") > 0);
    }

    @Test public void equalOrOlderDoesNotWin() {
        assertEquals(0, UpdateChecker.compareVersions("v4.5.3", "4.5.3"));
        assertTrue(UpdateChecker.compareVersions("v4.5.2", "4.5.3") < 0);
        assertEquals(0, UpdateChecker.compareVersions("4.5", "4.5.0"));
    }

    private static String read(String rel) throws Exception {
        String[] candidates = {rel, "app/" + rel, "../app/" + rel,
                "nexplayer/app/" + rel};
        for (String c : candidates) {
            File f = new File(c);
            if (f.isFile()) {
                return new String(Files.readAllBytes(f.toPath()),
                        StandardCharsets.UTF_8);
            }
        }
        fail("cannot locate " + rel);
        return "";
    }

    /** 4.5.9: the changelog sits behind its own button on a
     *  separate scrollable page, so Download/Install is reachable
     *  without scrolling the log; Back is the cancel (no Cancel
     *  button, no cross); the release button reads Release Page. */
    @Test public void updateDialogButtonsReachableWithoutLogScroll()
            throws Exception {
        String code = read("src/main/java/neel/nex/player/UpdateDialog.java");
        assertTrue(code.contains(
                "setNegativeButton(R.string.about_update_changelog"));
        assertTrue(code.contains("void showChangelog()"));
        assertFalse("Cancel button is back — Back is the cancel on TV",
                code.contains("android.R.string.cancel"));
        String strings = read("src/main/res/values/strings_port.xml");
        assertTrue(strings.contains(
                "<string name=\"about_update_open_release\">Release Page</string>"));
        assertTrue(strings.contains(
                "<string name=\"about_update_changelog\">Changelog</string>"));
    }

    @Test public void changelogMarkdownCleaned() {
        String out = UpdateChecker.cleanChangelog(
                "## Notes\n- **Fixed** thing\n- [link](https://example.com)");
        assertTrue(out.contains("Notes"));
        assertTrue(out.contains("\u2022 Fixed thing"));
        assertTrue(out.contains("link"));
    }
}
