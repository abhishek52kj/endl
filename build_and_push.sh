#!/bin/bash
# --- Script to build the final Docker image and tag it for sharing ---

# Project variables
IMAGE_NAME="end-user-management"
TAG="latest"

echo "1. Stopping and cleaning up old containers..."
docker compose down

echo "2. Building the final production image ($IMAGE_NAME:$TAG)..."
# Build the image using the Dockerfile and tag it
docker build -t $IMAGE_NAME:$TAG .

# --- This section assumes you will push to Docker Hub or a similar registry ---
# if [ -n "$DOCKER_USERNAME" ]; then
#     echo "3. Logging into Docker Hub..."
#     docker login -u "$DOCKER_USERNAME"
    
#     echo "4. Tagging for remote registry..."
#     docker tag $IMAGE_NAME:$TAG "$DOCKER_USERNAME/$IMAGE_NAME:$TAG"
    
#     echo "5. Pushing image to registry..."
#     docker push "$DOCKER_USERNAME/$IMAGE_NAME:$TAG"
#     echo "Image pushed successfully to $DOCKER_USERNAME/$IMAGE_NAME:$TAG"
# else
#     echo "3. Skipping push to registry (DOCKER_USERNAME not set)."
# fi

echo "--- Setup Complete ---"
echo "To run the application, execute: docker compose up -d"