# Carbure API for the server compatibility tests of the app (see ../README.md).
#
# Only PHP and mysqli: the Carbure sources are mounted from a checkout of the server
# repository, and served by its e2e router (tests/e2e/server/router.php).
# PHP 8.5, as the server's own image (docker/Dockerfile of the Carbure repository).
FROM php:8.5-cli-alpine

RUN docker-php-ext-install mysqli

WORKDIR /carbure
