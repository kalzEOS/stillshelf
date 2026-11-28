import unittest
from test_themes_on_device import connected_device, tests_passed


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


if __name__ == "__main__":
    unittest.main()
