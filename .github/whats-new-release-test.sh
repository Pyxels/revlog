#!/bin/sh
# usage: whats-new-release-test.sh <script>
#
# Runs the release step of WHATS-NEW.md on small files with the `awk` on the PATH and compares
# the file and the exit status with what each case expects.
set -eu

script=$1
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
failures=0

# expect <name> <version> <input> <status> <output>: input and output as printf formats
# shellcheck disable=SC2059
expect() {
  printf "$3" > "$dir/in.md"
  printf "$5" > "$dir/want.md"
  status=0
  sh "$script" "$2" "$dir/in.md" > /dev/null 2>&1 || status=$?
  if [ "$status" != "$4" ] || ! cmp -s "$dir/in.md" "$dir/want.md"; then
    echo "FAIL $1: status $status, want $4" >&2
    diff "$dir/want.md" "$dir/in.md" >&2 || true
    failures=$((failures + 1))
  fi
}

file="# What's new\n\nPreamble with a ## inside.\n\n- not a note\n\n## Unreleased\n\n- One coming.\n- Two coming.\n\n## 0.6.0\n\n- Something new.\n\n## 0.5.0\n\nNothing user-facing.\n"
released="# What's new\n\nPreamble with a ## inside.\n\n- not a note\n\n## Unreleased\n\n## 0.7.0\n\n- One coming.\n- Two coming.\n\n## 0.6.0\n\n- Something new.\n\n## 0.5.0\n\nNothing user-facing.\n"
expect moves-the-notes 0.7.0 "$file" 0 "$released"
expect is-idempotent 0.7.0 "$released" 0 "$released"
expect nothing-unreleased 0.5.1 "## Unreleased\n\n## 0.5.0\n\nNothing user-facing.\n" 0 \
  "## Unreleased\n\n## 0.5.1\n\nNothing user-facing.\n\n## 0.5.0\n\nNothing user-facing.\n"
expect first-release-no-final-break 0.1.0 "## Unreleased\n- A." 0 "## Unreleased\n\n## 0.1.0\n\n- A.\n"
expect only-the-heading 0.1.0 "## Unreleased" 0 "## Unreleased\n\n## 0.1.0\n\nNothing user-facing.\n"
expect keeps-no-final-break 0.5.1 "## Unreleased\n\n## 0.5.0\n\nNothing user-facing." 0 \
  "## Unreleased\n\n## 0.5.1\n\nNothing user-facing.\n\n## 0.5.0\n\nNothing user-facing."
expect crlf 0.6.0 "## Unreleased\r\n\r\n- A & b \\\\1 %%s.\r\n\r\n## 0.5.0\r\n\r\nNothing user-facing.\r\n" 0 \
  "## Unreleased\r\n\n## 0.6.0\n\n- A & b \\\\1 %%s.\n\n## 0.5.0\r\n\r\nNothing user-facing.\r\n"
expect already-released 0.5.0 "## Unreleased\n\n## 0.5.0\n\nNothing user-facing.\n" 0 \
  "## Unreleased\n\n## 0.5.0\n\nNothing user-facing.\n"
expect notes-but-already-released 0.6.0 "$file" 1 "$file"
expect older-than-the-newest 0.5.5 "$file" 1 "$file"
expect stray-line 0.6.0 "## Unreleased\n- A.\n  wrapped\n" 1 "## Unreleased\n- A.\n  wrapped\n"
expect marker-under-unreleased 0.6.0 "## Unreleased\nNothing user-facing.\n" 1 "## Unreleased\nNothing user-facing.\n"
expect heading-before-unreleased 0.6.0 "## 0.5.0\nNothing user-facing.\n## Unreleased\n" 1 \
  "## 0.5.0\nNothing user-facing.\n## Unreleased\n"
expect no-unreleased 0.6.0 "# x\n- A.\n" 1 "# x\n- A.\n"
expect empty-version "" "## Unreleased\n- A.\n" 2 "## Unreleased\n- A.\n"
expect leading-zero 01.2.3 "## Unreleased\n- A.\n" 2 "## Unreleased\n- A.\n"

if [ "$failures" -gt 0 ]; then
  echo "$failures case(s) failed" >&2
  exit 1
fi
