FROM jenkins/jenkins:lts-jdk21

USER root
# The official image does not ship the Docker command-line client. Copy it from Docker's own image.
COPY --from=docker:27-cli /usr/local/bin/docker /usr/local/bin/docker