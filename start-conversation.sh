#!/bin/bash

curl -s -X POST http://localhost:8080/api/conversations/start \
  -H "Content-Type: text/plain" 
  | jq
