#!/bin/bash

curl -s -X POST http://localhost:8080/api/conversations \
  -H "Content-Type: text/plain" \
  -d "Do you know John's credit score?" \
  | cat
