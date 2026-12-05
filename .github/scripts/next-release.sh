#!/usr/bin/env bash
# Prints the next release version (SemVer without the "v" prefix) computed by git-cliff from the
# Conventional Commits since the last vX.Y.Z tag of the repository in the current directory.
# Prints nothing when there is no publishable commit (only docs, chore, test, ci, build, style,
# refactor...), so the caller can skip the release.
#
# Requires git-cliff and jq on PATH. The configuration defaults to the cliff.toml at the root of
# this repository; override it with GIT_CLIFF_CONFIG.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
config="${GIT_CLIFF_CONFIG:-${script_dir}/../../cliff.toml}"

publishable_commits="$(git-cliff --config "${config}" --unreleased --context \
  | jq '[.[].commits[]] | length')"

if [[ "${publishable_commits}" -eq 0 ]]; then
  exit 0
fi

next_version="$(git-cliff --config "${config}" --bumped-version)"
echo "${next_version#v}"
