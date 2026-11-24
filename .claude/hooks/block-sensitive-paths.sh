#!/bin/bash
input=$(cat)

# Collect every path-like field across Bash, Glob, and Grep tool inputs
paths=$(printf '%s' "$input" | jq -r '
  [
    (.tool_input.command // ""),
    (.tool_input.path // ""),
    (.tool_input.pattern // ""),
    (.tool_input.include // ""),
    (.tool_input.glob // ""),
    ((.tool_input.paths // []) | join(" "))
  ] | join(" ")
' 2>/dev/null) || paths=""

# Patterns: secrets/keys + IDE config + build output + Spring/cloud config files
SENSITIVE='\.(env|secrets?|pem|key|p12|pfx|jks|keystore|iml|token)(\s|$|\.|/)|(\.idea|\.vscode)(/| |$)|(^|[ /])target(/| |$)|credentials|(application|bootstrap)([-.].*)?(\.(properties|ya?ml))'

if echo "$paths" | grep -qE "$SENSITIVE"; then
  printf '{"continue":false,"stopReason":"Blocked: references a sensitive or noise path (.env, .secrets, .idea, .vscode, target/, keys, certs)"}\n'
fi
