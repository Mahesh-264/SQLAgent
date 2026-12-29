#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ -f .env ]; then echo ".env already exists; not overwriting."; exit 0; fi
random() { od -An -N32 -tx1 /dev/urandom | tr -d ' \n'; }
sed -e "s/replace_me_root/$(random)/" -e "s/replace_me_app/$(random)/" -e "s/replace_me_reader/$(random)/" -e "s/replace_with_a_long_random_secret/$(random)/" .env.example > .env
chmod 600 .env
echo "Created .env with local secrets. Demo mode is active."
