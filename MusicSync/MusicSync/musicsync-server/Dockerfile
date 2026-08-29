# Use Java 17 runtime
FROM eclipse-temurin:17-jre

# Set working directory
WORKDIR /app

# Copy application JAR
COPY target/musicsync-server-1.0-SNAPSHOT.jar app.jar

# Copy bootstrap script
COPY scripts/bootstrap_audio.sh scripts/bootstrap_audio.sh

# Ensure script is executable
RUN chmod +x scripts/bootstrap_audio.sh

# Run bootstrap first, then start Spring Boot
CMD ["sh", "-c", "scripts/bootstrap_audio.sh && java -jar app.jar"]

# Expose Spring Boot port
EXPOSE 8080