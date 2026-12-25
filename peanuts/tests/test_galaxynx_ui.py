"""GalaxyNX Ultra (Samsung S24 Ultra) Console Hero UI, In-Game Command Deck, Obsidian HUD & CI Signing tests."""
import pathlib
import re
import unittest

REPO = pathlib.Path(__file__).resolve().parents[2]
APP = REPO / 'android/app/src'
NX_UI = APP / 'main/java/dev/galaxynx/ui'
LAUNCHER = APP / 'main/java/dev/nxnative/android'
PEANUTS_RES = APP / 'peanuts/res'


def parse_hex_color(src: str, name: str) -> int:
    m = re.search(rf'public\s+static\s+final\s+int\s+{name}\s*=\s*0x([0-9A-Fa-f]{{8}})\s*;', src)
    assert m, f'missing color constant {name}'
    return int(m.group(1), 16)


def rel_luminance(argb: int) -> float:
    def ch(v: int) -> float:
        s = v / 255.0
        return s / 12.92 if s <= 0.03928 else ((s + 0.055) / 1.055) ** 2.4
    r, g, b = (argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF
    return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)


def contrast_ratio(c1: int, c2: int) -> float:
    l1, l2 = rel_luminance(c1), rel_luminance(c2)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


class GalaxyNxUiTest(unittest.TestCase):
    def test_design_system_wcag_contrast(self):
        src = (NX_UI / 'NxTheme.java').read_text(encoding='utf-8')
        bg = parse_hex_color(src, 'BG_VOID')
        elev = parse_hex_color(src, 'BG_ELEVATED')
        text_primary = parse_hex_color(src, 'TEXT_PRIMARY')
        text_secondary = parse_hex_color(src, 'TEXT_SECONDARY')
        accent = parse_hex_color(src, 'ACCENT')
        on_accent = parse_hex_color(src, 'TEXT_ON_ACCENT')
        ok = parse_hex_color(src, 'STATUS_OK')
        warn = parse_hex_color(src, 'STATUS_WARN')
        danger = parse_hex_color(src, 'STATUS_DANGER')

        self.assertGreaterEqual(contrast_ratio(text_primary, bg), 14.0)
        self.assertGreaterEqual(contrast_ratio(text_secondary, bg), 7.0)
        self.assertGreaterEqual(contrast_ratio(text_secondary, elev), 6.0)
        self.assertGreaterEqual(contrast_ratio(on_accent, accent), 7.0)
        for col in (accent, ok, warn, danger):
            self.assertGreaterEqual(contrast_ratio(col, bg), 4.5)

    def test_console_hero_screens_present(self):
        required = [
            'NxTheme.java', 'NxGlass.java', 'NxIcons.java', 'NxComponents.java',
            'NxModels.java', 'NxHostActions.java', 'NxShell.java', 'NxSetupOverlay.java',
            'NxLibraryScreen.java', 'NxGameHub.java', 'NxBuildsScreen.java',
            'NxDriversScreen.java', 'NxSystemScreen.java', 'NxInGameMenu.java',
        ]
        for fname in required:
            p = NX_UI / fname
            self.assertTrue(p.is_file(), f'missing {p}')
        self.assertTrue((LAUNCHER / 'NxMainBridge.java').is_file())
        self.assertTrue((APP / 'main/java/dev/peanuts/ui/NxPeanutsLibrary.java').is_file())

    def test_first_run_setup_and_peanuts_scanner_wired(self):
        shell = (NX_UI / 'NxShell.java').read_text(encoding='utf-8')
        self.assertIn('NxSetupOverlay', shell)
        self.assertIn('host.isSetupNeeded()', shell)

        bridge = (LAUNCHER / 'NxMainBridge.java').read_text(encoding='utf-8')
        self.assertIn('NxPeanutsLibrary.scanSync', bridge)
        self.assertIn('NxPeanutsLibrary.pickGamesFolder', bridge)
        self.assertIn('NxPeanutsLibrary.startBuild', bridge)

        facade = (APP / 'main/java/dev/peanuts/ui/NxPeanutsLibrary.java').read_text(encoding='utf-8')
        self.assertIn('new LibraryScanner', facade)
        self.assertIn('FolderKinds.GAMES', facade)
        self.assertIn('BuildPipeline.start', facade)

    def test_zero_overlap_docked_shell_and_oneui_layout(self):
        shell = (NX_UI / 'NxShell.java').read_text(encoding='utf-8')
        self.assertIn('mainLayout.setOrientation(LinearLayout.VERTICAL)', shell)
        self.assertIn('mainLayout.setOrientation(LinearLayout.HORIZONTAL)', shell)

        comp = (NX_UI / 'NxComponents.java').read_text(encoding='utf-8')
        self.assertIn('public static LinearLayout rowPair(', comp)
        self.assertIn('val.setMaxWidth(', comp)

        lib = (NX_UI / 'NxLibraryScreen.java').read_text(encoding='utf-8')
        self.assertIn('buildGameCard(', lib)
        self.assertIn('FILTER_READY', lib)
        self.assertIn('FILTER_BUILD', lib)

        drv = (NX_UI / 'NxDriversScreen.java').read_text(encoding='utf-8')
        self.assertIn('NxComponents.rowPair(', drv)

        bld = (NX_UI / 'NxBuildsScreen.java').read_text(encoding='utf-8')
        self.assertIn('NxComponents.rowPair(', bld)

        gm = (APP / 'main/java/dev/peanuts/ingame/GameMenu.java').read_text(encoding='utf-8')
        self.assertIn('HorizontalScrollView', gm)

        glass = (NX_UI / 'NxGlass.java').read_text(encoding='utf-8')
        self.assertNotIn('SpecularGlass', glass)
        self.assertIn('NxSwitch', comp)
        self.assertIn('navIconPills', shell)

    def test_main_activity_uses_nxshell_and_no_legacy_bananas(self):
        main = (LAUNCHER / 'MainActivity.java').read_text(encoding='utf-8')
        self.assertIn('dev.galaxynx.ui.NxShell', main)
        self.assertIn('new NxMainBridge(this)', main)
        self.assertIn('Ondevice.attachHeadless(this)', main)
        for forbidden in ('BananaBackgroundView', 'Peanuts cracked', 'buildHome(', 'buildSettings(', 'emptyCard('):
            self.assertNotIn(forbidden, main, f'legacy UI symbol still present in MainActivity: {forbidden}')

    def test_zero_banana_or_peanut_drawing_on_surfaces(self):
        bg = (LAUNCHER / 'BananaBackgroundView.java').read_text(encoding='utf-8')
        self.assertNotIn('ic_banana', bg)
        self.assertNotIn('BananaGrid', bg)
        prep = (APP / 'main/java/dev/peanuts/ui/PrepareCover.java').read_text(encoding='utf-8')
        self.assertNotIn('PeanutArt', prep)
        start = (APP / 'main/java/dev/peanuts/ui/StartCover.java').read_text(encoding='utf-8')
        self.assertNotIn('PeanutArt', start)

    def test_ingame_command_deck_and_obsidian_hud(self):
        gm = (APP / 'main/java/dev/peanuts/ingame/GameMenu.java').read_text(encoding='utf-8')
        self.assertIn('Gravity.CENTER', gm)
        self.assertIn('NxInGameMenu.populateTelemetry', gm)
        self.assertIn('Выйти из игры?', gm)

        hud = (APP / 'main/java/dev/peanuts/overlay/Hud.java').read_text(encoding='utf-8')
        self.assertIn('p.getString(STYLE, "pill")', hud)

    def test_adaptive_icon_and_theme_manifest(self):
        manifest = (APP / 'main/AndroidManifest.xml').read_text(encoding='utf-8')
        self.assertIn('android:theme="@style/Theme.GalaxyNX"', manifest)
        for icon_xml in (
            PEANUTS_RES / 'mipmap-anydpi-v26/ic_launcher.xml',
            PEANUTS_RES / 'mipmap-anydpi-v26/ic_launcher_round.xml',
            PEANUTS_RES / 'drawable/ic_launcher_background.xml',
            PEANUTS_RES / 'drawable/ic_launcher_foreground.xml',
            PEANUTS_RES / 'drawable/ic_launcher_monochrome.xml',
            PEANUTS_RES / 'values/galaxynx_theme.xml',
        ):
            self.assertTrue(icon_xml.is_file(), f'missing {icon_xml}')
            content = icon_xml.read_text(encoding='utf-8')
            self.assertNotIn('ic_banana', content)

    def test_persistent_ci_debug_keystore(self):
        wf = (REPO / '.github/workflows/build-s24u-apk.yml').read_text(encoding='utf-8')
        self.assertIn('~/.android/debug.keystore', wf)
        self.assertIn('galaxynx-s24u-debug-keystore-v1', wf)
        self.assertIn('keytool -genkeypair', wf)


if __name__ == '__main__':
    unittest.main()
