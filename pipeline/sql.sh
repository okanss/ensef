#!/bin/bash
exec mysql --defaults-file=$ENSEF_HOME/mysql/my.cnf -uroot --default-character-set=utf8mb4 "$@"
