"""Guard Android file/link associations (including TV and vivo's shared manifest)."""
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
ROOT = Path(__file__).resolve().parents[1]
ACTION_VIEW = "android.intent.action.VIEW"
ACTION_SEND = "android.intent.action.SEND"
AUDIO_APPLICATION_TYPES = {
    "application/ogg", "application/x-ogg", "application/flac",
    "application/x-flac", "application/x-dsf", "application/x-dff",
}
MUSIC_HOSTS = {
    "music.youtube.com", "www.youtube.com", "youtube.com", "m.youtube.com",
    "youtu.be", "open.spotify.com", "spotify.link",
    "jam.clashgram.org", "jam.clashprojects.qd.je",
}


def values(nodes, name):
    return {node.get(ANDROID + name) for node in nodes if node.get(ANDROID + name)}


def activity_filters(manifest, action):
    tree = ET.parse(manifest)
    return [
        element for element in tree.findall("./application/activity/intent-filter")
        if action in values(element.findall("action"), "name")
    ]


class OpenWithTest(unittest.TestCase):
    def setUp(self):
        self.manifests = [ROOT / "app/src/main/AndroidManifest.xml",
                          ROOT / "app/src/tv/AndroidManifest.xml"]

    def test_files_require_audio_mime(self):
        for manifest in self.manifests:
            with self.subTest(manifest=manifest.name, variant=manifest.parent.name):
                types = set()
                for filt in activity_filters(manifest, ACTION_VIEW):
                    data = filt.findall("data")
                    schemes = values(data, "scheme")
                    mimes = values(data, "mimeType")
                    # A MIME-only filter can match both content and file URIs.
                    if schemes and not schemes.intersection({"content", "file"}):
                        continue
                    self.assertTrue(mimes, "Untyped file intent captures unrelated attachments")
                    for mime in mimes:
                        self.assertTrue(
                            mime.startswith("audio/") or mime in AUDIO_APPLICATION_TYPES,
                            f"Unrelated attachment MIME registered: {mime}",
                        )
                    types |= mimes
                self.assertIn("audio/*", types)
                self.assertTrue(AUDIO_APPLICATION_TYPES <= types)

    def test_web_links_have_only_explicit_supported_hosts(self):
        for manifest in self.manifests:
            hosts = set()
            for filt in activity_filters(manifest, ACTION_VIEW):
                data = filt.findall("data")
                if not values(data, "scheme").intersection({"http", "https"}):
                    continue
                registered = values(data, "host")
                self.assertTrue(registered, "Unrestricted web intent captures unrelated URLs")
                self.assertTrue(registered <= MUSIC_HOSTS | {"origin-island.vivo.com"})
                hosts |= registered
            self.assertTrue(MUSIC_HOSTS <= hosts)

    def test_share_target_is_text_only(self):
        for manifest in self.manifests:
            filters = activity_filters(manifest, ACTION_SEND)
            self.assertTrue(filters)
            for filt in filters:
                self.assertEqual(values(filt.findall("data"), "mimeType"), {"text/plain"})


if __name__ == "__main__":
    unittest.main()
