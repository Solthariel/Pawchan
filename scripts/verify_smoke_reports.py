"""Fail closed unless all modules produced fresh, complete, successful device reports."""
from pathlib import Path
import argparse
import sys
import xml.etree.ElementTree as ET

MODULES = ('app', 'data/database', 'update', 'core/ui', 'core/media',
           'feature/composer', 'feature/thread', 'feature/applock')
COUNTS = ('tests', 'failures', 'errors', 'skipped')


def counts(node):
    result = {}
    for key in COUNTS:
        text = node.get(key)
        if text is None or not text.isdigit():
            raise ValueError(f'missing or invalid {key}')
        result[key] = int(text)
    return result


def inspect_file(path, since_ns):
    if path.stat().st_mtime_ns <= since_ns:
        raise ValueError('stale report')
    root = ET.parse(path).getroot()
    if root.tag != 'testsuites':
        raise ValueError('expected testsuites root')
    suites = root.findall('testsuite')
    if not suites:
        raise ValueError('no test suites')
    sums = dict.fromkeys(COUNTS, 0)
    devices = set()
    issues = []
    for suite in suites:
        expected = counts(suite)
        cases = suite.findall('testcase')
        actual = {'tests': len(cases), 'failures': 0, 'errors': 0, 'skipped': 0}
        suite_devices = {p.get('value') for p in suite.findall('./properties/property') if p.get('name') == 'device'}
        if len(suite_devices) != 1 or not next(iter(suite_devices)):
            raise ValueError('missing or ambiguous device identity')
        devices.update(suite_devices)
        for case in cases:
            for tag, key in (('failure', 'failures'), ('error', 'errors'), ('skipped', 'skipped')):
                node = case.find(tag)
                if node is not None:
                    actual[key] += 1
                    lines = [line.strip() for line in (node.text or '').splitlines() if line.strip()]
                    detail = f' ({lines[0]})' if lines else ''
                    owner = case.get('classname') or suite.get('name', '?')
                    issues.append(f"{owner}#{case.get('name', '?')}: {tag}{detail}")
        if expected != actual:
            raise ValueError(f'inconsistent suite counts: {suite.get("name", "?")}')
        for key in COUNTS:
            sums[key] += actual[key]
    if len(devices) != 1:
        raise ValueError('multiple devices in one report')
    if counts(root) != sums:
        raise ValueError('inconsistent aggregate counts')
    if sums['tests'] == 0:
        raise ValueError('zero tests')
    return sums, next(iter(devices)), issues


def check_all(root, since_ns):
    results, issues, device_sets = {}, [], []
    for module in MODULES:
        folder = root / module / 'build/outputs/androidTest-results/connected'
        reports = sorted(folder.rglob('TEST-*.xml')) if folder.is_dir() else []
        if not reports:
            issues.append(f'{module}: missing XML reports in {folder}')
            continue
        total = dict.fromkeys(COUNTS, 0)
        devices = set()
        for report in reports:
            try:
                values, device, failures = inspect_file(report, since_ns)
            except (OSError, ValueError, ET.ParseError) as error:
                issues.append(f'{module}: {report}: {error}')
                continue
            if device in devices:
                issues.append(f'{module}: duplicate device report: {device}')
            devices.add(device)
            issues.extend(f'{module}: {failure}' for failure in failures)
            for key in COUNTS:
                total[key] += values[key]
        results[module] = total
        device_sets.append((module, devices))
    if device_sets and any(devices != device_sets[0][1] for _, devices in device_sets):
        issues.append('device sets differ across modules')
    return results, issues


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, required=True)
    parser.add_argument('--marker', type=Path, required=True)
    args = parser.parse_args()
    try:
        since_ns = args.marker.stat().st_mtime_ns
        results, issues = check_all(args.root, since_ns)
    except OSError as error:
        print(f'DEVICE REPORTS: FAIL: {error}', file=sys.stderr)
        return 1
    for module, values in results.items():
        print(f'{module}: ' + ', '.join(f'{key}={values[key]}' for key in COUNTS))
    for issue in issues:
        print(f'DEVICE REPORTS: FAIL: {issue}', file=sys.stderr)
    if issues:
        return 1
    print('DEVICE REPORTS: PASS')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
