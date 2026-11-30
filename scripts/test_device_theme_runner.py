import unittest
from test_themes_on_device import connected_device, tests_passed, playback_is_active


class DeviceThemeRunnerTest(unittest.TestCase):
    def test_only_authorized_devices_are_selected(self):
        output = "List of devices attached\none\tdevice\ntwo\tunauthorized\nthree\toffline\n"
        self.assertEqual("one", connected_device(output))
        with self.assertRaises(RuntimeError):
            connected_device(output, "two")
        with self.assertRaises(RuntimeError):
            connected_device("List of devices attached\n")

    def test_multiple_devices_require_an_explicit_choice(self):
        output = "one\tdevice\ntwo\tdevice\n"
        with self.assertRaises(RuntimeError):
            connected_device(output)
        self.assertEqual("two", connected_device(output, "two"))

    def test_instrumentation_exit_zero_is_not_itself_success(self):
        self.assertTrue(tests_passed("Time: 14\n\nOK (4 tests)\n"))
        self.assertTrue(tests_passed("OK (1 test)"))
        self.assertFalse(tests_passed("INSTRUMENTATION_CODE: 0"))
        self.assertFalse(tests_passed("FAILURES!!!\nTests run: 4, Failures: 1"))
        self.assertFalse(tests_passed("OK (4 tests)\nProcess crashed"))

    def test_inactive_stale_session_does_not_block_but_active_session_does(self):
        stale = "package=com.stillshelf.app\nactive=false\nstate=PlaybackState {state=PLAYING(3), position=123}\n"
        paused = "package=com.stillshelf.app\nactive=true\nstate=PlaybackState {state=PAUSED(2), position=123}\n"
        self.assertFalse(playback_is_active(stale + paused, ""))
        self.assertTrue(playback_is_active(stale + paused.replace("PAUSED(2)", "PLAYING(3)"), ""))

    def test_real_audio_blocks_even_when_session_state_is_inactive_or_stale(self):
        active = "  AudioPlaybackConfiguration piid:3 state:started attr:AudioAttributes\n"
        self.assertTrue(playback_is_active("package=app\nactive=false\n", active))
        self.assertFalse(playback_is_active("", active.replace("state:started", "state:idle")))
        self.assertFalse(playback_is_active("", "### Playback activity\n" + active))


if __name__ == "__main__":
    unittest.main()
