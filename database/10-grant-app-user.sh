#!/bin/bash
set -eu

for schema in talentsync_auth talentsync_jobs talentsync_applications talentsync_recruitment talentsync_profiles; do
  mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" \
    -e "GRANT ALL PRIVILEGES ON \`${schema}\`.* TO '${MYSQL_USER}'@'%';"
done
