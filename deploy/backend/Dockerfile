FROM eclipse-temurin:17-jre-jammy

# Apache POI SXSSFWorkbook initializes AWT font metrics when creating a sheet.
# Keep fontconfig and a basic font family in the runtime image for headless exports.
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
    && fc-cache -f \
    && rm -rf /var/lib/apt/lists/*

ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    TZ=Asia/Shanghai

WORKDIR /usr/local

# Mount medical-search-admin.jar at runtime.
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "/usr/local/medical-search-admin.jar"]
