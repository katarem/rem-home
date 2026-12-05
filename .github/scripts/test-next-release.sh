#!/usr/bin/env bash
# Tests next-release.sh against throwaway git repositories with synthetic commits.
# Requires git-cliff (e.g. `uv tool install git-cliff==2.14.2`) and jq on PATH.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
next_release="${script_dir}/next-release.sh"
work_dir="$(mktemp -d)"
trap 'rm -rf "${work_dir}"' EXIT

failures=0

# new_repo <name> [tag]: creates a repository with an initial commit, optionally tagged.
new_repo() {
  local repo="${work_dir}/$1"
  git init --quiet --initial-branch=main "${repo}"
  git -C "${repo}" config user.name "Test"
  git -C "${repo}" config user.email "test@example.com"
  git -C "${repo}" config commit.gpgsign false
  git -C "${repo}" config tag.gpgsign false
  commit "${repo}" "chore: initial commit"
  if [[ $# -ge 2 ]]; then
    git -C "${repo}" tag "$2"
  fi
  echo "${repo}"
}

# commit <repo> <message>: creates an empty commit with the given (possibly multi-line) message.
commit() {
  git -C "$1" commit --quiet --allow-empty --message "$2"
}

# expect <case> <repo> <expected version or empty>
expect() {
  local actual
  actual="$(cd "$2" && "${next_release}" 2>/dev/null)"
  if [[ "${actual}" == "$3" ]]; then
    echo "PASS: $1 -> '${actual}'"
  else
    echo "FAIL: $1 -> expected '$3' but got '${actual}'"
    failures=$((failures + 1))
  fi
}

repo="$(new_repo only-non-publishable v0.1.0)"
commit "${repo}" "docs: describe the configuration"
commit "${repo}" "chore(deps): update dependencies"
commit "${repo}" "chore(release): 0.1.0 [skip ci]"
expect "docs/chore only -> no release" "${repo}" ""

repo="$(new_repo fix v0.1.0)"
commit "${repo}" "docs: describe the configuration"
commit "${repo}" "fix(home): hide apps outside the user's groups"
expect "fix -> patch" "${repo}" "0.1.1"

repo="$(new_repo perf v1.2.3)"
commit "${repo}" "perf: cache icons"
expect "perf -> patch" "${repo}" "1.2.4"

repo="$(new_repo feat v0.1.0)"
commit "${repo}" "fix: typo"
commit "${repo}" "feat(admin): edit the welcome message"
expect "feat -> minor" "${repo}" "0.2.0"

repo="$(new_repo breaking-bang v1.2.3)"
commit "${repo}" "feat!: rename configuration variables"
expect "feat! -> major" "${repo}" "2.0.0"

repo="$(new_repo breaking-footer v0.3.1)"
commit "${repo}" "$(printf 'refactor: drop the legacy header mode\n\nBREAKING CHANGE: REM_HOME_AUTH_MODE=legacy is no longer accepted')"
expect "BREAKING CHANGE footer -> major" "${repo}" "1.0.0"

repo="$(new_repo first-release)"
commit "${repo}" "build: bootstrap the project"
commit "${repo}" "feat: add the launcher"
expect "no tags + feat -> 0.1.0" "${repo}" "0.1.0"

repo="$(new_repo first-release-non-publishable)"
commit "${repo}" "build: bootstrap the project"
expect "no tags + build only -> no release" "${repo}" ""

if [[ "${failures}" -gt 0 ]]; then
  echo "${failures} case(s) failed"
  exit 1
fi
echo "All cases passed"
