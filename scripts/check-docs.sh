#!/usr/bin/env bash
# Checks that the project documentation is complete and in sync with the code:
#   - the required documents exist (README, ROADMAP, LICENSE, ADRs) and contain their required sections;
#   - every REM_HOME_* variable used in src/main/resources/application.yml (read dynamically) is documented in the
#     README configuration table, together with the Spring variables users must know about;
#   - every REM_HOME_* variable mentioned in the docs exists in the configuration (no stale or invented variables);
#   - relative links and README anchors resolve.
# Prints "OK" and exits 0 when everything passes; otherwise lists every problem and exits 1.
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

readme="README.md"
roadmap="ROADMAP.md"
license="LICENSE"
application_config="src/main/resources/application.yml"
adrs=(
  "docs/adr/0001-single-repository-and-image.md"
  "docs/adr/0002-store-images-in-postgresql.md"
)
# Files where non-production REM_HOME_* variables (test database) are defined.
variable_sources=(
  "$application_config"
  "src/test/resources/application-localdb.yml"
  "build.gradle.kts"
)
required_readme_sections=(
  "Features"
  "Requirements"
  "Quick start"
  "First steps"
  "Configuration"
  "OIDC mode with Authelia"
  "Groups in the ID token"
  "Logout"
  "Forward-auth mode"
  "Security warning: trusted proxies"
  "Traefik"
  "Nginx"
  "Caddy"
  "Other identity providers"
  "Reverse proxy and sub-path deployment"
  "Manual verification checklist"
  "Local development"
  "Tests without Docker"
  "Releases"
  "Branch protection"
  "Making the container image public"
  "License"
)
required_adr_sections=(
  "Context and Problem Statement"
  "Considered Options"
  "Decision Outcome"
  "Consequences"
)
# Spring variables that are part of the user-facing configuration but are not REM_HOME_* variables.
required_spring_variables=(
  "SPRING_DATASOURCE_URL"
  "SPRING_DATASOURCE_USERNAME"
  "SPRING_DATASOURCE_PASSWORD"
  "SERVER_SERVLET_CONTEXT_PATH"
)

errors=()

fail() {
  errors+=("$1")
}

# Prints the lines of a Markdown file that are outside fenced code blocks.
markdown_prose() {
  awk '/^[[:space:]]*(```|~~~)/ { in_fence = !in_fence; next } !in_fence { print }' "$1"
}

# Prints the headings (without the leading #) of a Markdown file.
markdown_headings() {
  markdown_prose "$1" | sed -nE 's/^#{1,6}[[:space:]]+(.*[^[:space:]])[[:space:]]*$/\1/p'
}

# GitHub-style anchor of a heading: lowercase, drop punctuation except "-" and "_", spaces to "-".
github_anchor() {
  printf '%s' "$1" | tr '[:upper:]' '[:lower:]' | sed -E 's/[^a-z0-9 _-]//g; s/ /-/g'
}

# Prints the REM_HOME_* variable names found in the given files, one per line, sorted and unique.
rem_home_variables() {
  grep -ohE 'REM_HOME_[A-Z0-9_]*[A-Z0-9]' "$@" 2>/dev/null | sort -u || true
}

check_file_exists() {
  local file="$1"
  if [[ ! -s "$file" ]]; then
    fail "missing or empty file: $file"
    return 1
  fi
}

check_sections() {
  local file="$1"
  shift
  local headings section
  headings="$(markdown_headings "$file")"
  for section in "$@"; do
    if ! grep -qiF -- "$section" <<<"$headings"; then
      fail "$file: missing section heading containing '$section'"
    fi
  done
}

check_relative_links() {
  local file="$1" target path anchor heading
  local base_dir anchors=""
  base_dir="$(dirname "$file")"
  while IFS= read -r heading; do
    anchors+="$(github_anchor "$heading")"$'\n'
  done < <(markdown_headings "$file")
  while IFS= read -r target; do
    [[ -z "$target" ]] && continue
    case "$target" in
      http://* | https://* | mailto:*) continue ;;
    esac
    path="${target%%#*}"
    anchor=""
    [[ "$target" == *"#"* ]] && anchor="${target#*#}"
    if [[ -n "$path" ]]; then
      if [[ ! -e "$base_dir/$path" ]]; then
        fail "$file: broken link to '$target'"
      fi
    elif [[ -n "$anchor" ]]; then
      if ! grep -qxF -- "$anchor" <<<"$anchors"; then
        fail "$file: link to missing anchor '#$anchor'"
      fi
    fi
  done < <(markdown_prose "$file" | grep -oE '\]\([^)[:space:]]+\)' | sed -E 's/^\]\((.*)\)$/\1/' || true)
}

# 1. Required files and sections.
if check_file_exists "$readme"; then
  check_sections "$readme" "${required_readme_sections[@]}"
fi
if check_file_exists "$roadmap"; then
  check_sections "$roadmap" "Roadmap"
fi
if check_file_exists "$license"; then
  grep -q '^MIT License' "$license" || fail "$license: not an MIT license"
  grep -q 'Copyright (c) [0-9]\{4\} katarem' "$license" || fail "$license: missing copyright holder 'katarem'"
fi
for adr in "${adrs[@]}"; do
  if check_file_exists "$adr"; then
    check_sections "$adr" "${required_adr_sections[@]}"
    grep -qE '^- Status: (Proposed|Accepted|Deprecated|Superseded)' "$adr" || fail "$adr: missing '- Status:' line"
  fi
done

# 2. Every configuration variable is documented in the README configuration table.
if [[ ! -f "$application_config" ]]; then
  fail "missing $application_config"
elif [[ -f "$readme" ]]; then
  mapfile -t config_variables < <(rem_home_variables "$application_config")
  if [[ ${#config_variables[@]} -eq 0 ]]; then
    fail "$application_config: no REM_HOME_* variables found (unexpected; check the extraction)"
  fi
  for variable in "${config_variables[@]}" "${required_spring_variables[@]}"; do
    if ! grep -qE "^\| \`$variable\` \|" "$readme"; then
      fail "$readme: variable $variable is not documented in the configuration table"
    fi
  done
fi

# 3. The docs do not mention REM_HOME_* variables that do not exist.
existing_sources=()
for source in "${variable_sources[@]}"; do
  [[ -f "$source" ]] && existing_sources+=("$source")
done
documentation_files=()
for doc in "$readme" "$roadmap" "${adrs[@]}"; do
  [[ -f "$doc" ]] && documentation_files+=("$doc")
done
if [[ ${#existing_sources[@]} -gt 0 && ${#documentation_files[@]} -gt 0 ]]; then
  known_variables="$(rem_home_variables "${existing_sources[@]}")"
  while IFS= read -r variable; do
    [[ -z "$variable" ]] && continue
    if ! grep -qxF -- "$variable" <<<"$known_variables"; then
      fail "documentation mentions $variable, which is not defined in ${existing_sources[*]}"
    fi
  done < <(rem_home_variables "${documentation_files[@]}")
fi

# 4. Relative links and anchors resolve.
for doc in "${documentation_files[@]}"; do
  check_relative_links "$doc"
done

if [[ ${#errors[@]} -gt 0 ]]; then
  printf 'Documentation check failed:\n' >&2
  printf '  - %s\n' "${errors[@]}" >&2
  exit 1
fi

echo "OK"
