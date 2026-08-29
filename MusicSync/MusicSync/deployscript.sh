#!/bin/bash

IMAGE_VERSION=$1

if [ -z "$IMAGE_VERSION" ]; then
  echo "Usage: ./deploy.sh <image_version>"
  exit 1
fi

mvn clean package || exit 1
cd musicsync-server/ || exit 1

docker build -t "musync-server:$IMAGE_VERSION" .
docker tag "musync-server:$IMAGE_VERSION" "w0lvit0r/musync-server:$IMAGE_VERSION"
docker push "w0lvit0r/musync-server:$IMAGE_VERSION"