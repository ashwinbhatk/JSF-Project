#!/usr/bin/env bash
set -euo pipefail

: "${MYSQL_CONFIG_FILE:?Set MYSQL_CONFIG_FILE to a private MySQL client option file outside the repository}"
repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"

mysql_args=("--defaults-extra-file=$MYSQL_CONFIG_FILE" --protocol=TCP --host=127.0.0.1 --port=3306 --database=jsf_sso)
mysql_version="$(mysql "${mysql_args[@]}" --batch --skip-column-names --execute='SELECT VERSION()')"
if [[ "$mysql_version" != 8.* ]]; then
    echo 'Schema installation requires MySQL 8.' >&2
    exit 1
fi
table_count="$(mysql "${mysql_args[@]}" --batch --skip-column-names --execute="SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'jsf_sso'")"
if [[ "$table_count" != 0 ]]; then
    echo 'Refusing initial migration: jsf_sso already contains tables. Inspect the existing schema first.' >&2
    exit 1
fi
mysql "${mysql_args[@]}" < "$repo_root/idp-server/src/main/resources/db/migration/V001__identity_schema.sql"
echo 'Applied V001. Run the MySQL integration verification before starting the IdP.'
