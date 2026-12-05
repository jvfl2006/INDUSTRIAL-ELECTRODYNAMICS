import contextlib
import io
import pathlib
import sys
import tempfile
import unittest
from unittest.mock import patch
import regression_report

class RegressionReportTest(unittest.TestCase):
    def invoke(self, current, baseline=None):
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            candidate = root / "candidate"
            candidate.mkdir()
            if current is not None:
                (candidate / "TEST-example.xml").write_text(current)
            args = ["regression_report.py", str(candidate), "--output", str(root / "report.md")]
            if baseline is not None:
                ref = root / "reference"
                ref.mkdir()
                (ref / "TEST-example.xml").write_text(baseline)
                args.extend(["--baseline", str(ref)])
            with patch.object(sys, "argv", args), contextlib.redirect_stdout(io.StringIO()):
                code = regression_report.main()
            return code, (root / "report.md").read_text()

    @staticmethod
    def suite(body):
        return "<testsuite>" + body + "</testsuite>"

    def test_empty_results_are_not_success(self):
        code, output = self.invoke(None)
        self.assertEqual(1, code)
        self.assertIn("incomplete evidence", output)

    def test_failure_or_skipped_baseline_case_is_not_success(self):
        passed = self.suite('<testcase classname="X" name="original"/>')
        for child in ("<failure/>", "<skipped/>", "<error/>"):
            code, output = self.invoke(self.suite('<testcase classname="X" name="original">' + child + '</testcase>'), passed)
            self.assertEqual(1, code)
            self.assertIn("BASELINE REGRESSION", output)

    def test_disappeared_case_is_detected(self):
        code, output = self.invoke(self.suite('<testcase classname="X" name="new"/>'),
                                   self.suite('<testcase classname="X" name="original"/>'))
        self.assertEqual(1, code)
        self.assertIn("MISSING", output)

    def test_passing_shared_and_added_cases_are_reported(self):
        baseline = self.suite('<testcase classname="X" name="original"/>')
        candidate = self.suite('<testcase classname="X" name="original"/><testcase classname="X" name="new"/>')
        code, output = self.invoke(candidate, baseline)
        self.assertEqual(0, code)
        self.assertIn("1 passing test identities shared", output)
        self.assertIn("New test identities: 1", output)
        self.assertIn("NOT VERIFIED", output)

    def test_failed_baseline_is_not_a_valid_reference(self):
        code, _ = self.invoke(self.suite('<testcase classname="X" name="original"/>'),
                              self.suite('<testcase classname="X" name="original"><failure/></testcase>'))
        self.assertEqual(1, code)

if __name__ == "__main__":
    unittest.main()
