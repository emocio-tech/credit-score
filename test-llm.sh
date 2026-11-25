#!/bin/bash

curl -s -X POST http://localhost:8080/api/conversations?conversationId=${2}/messages \
  -H "Content-Type: text/plain" \
  -d "${1}" \
  | jq
