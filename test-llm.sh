#!/bin/bash

curl -s -X POST "http://localhost:8080/api/conversations/${2}/messages" \
  -H "Content-Type: application/json" \
  -d "{\"message\": \"${1}\"}" \
  | jq
