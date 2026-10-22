Write-Host "=== 1. Removing custom firewall config ===" -ForegroundColor Cyan
Remove-Item "$env:APPDATA\containers\containers.conf.d\network.conf" -Force -ErrorAction SilentlyContinue

Write-Host "=== 2. Stopping Podman machine ===" -ForegroundColor Cyan
podman machine stop

Write-Host "=== 3. Switching Podman machine back to rootless mode ===" -ForegroundColor Cyan
podman machine set --rootful=false

Write-Host "=== 4. Starting Podman machine ===" -ForegroundColor Cyan
podman machine start

Write-Host "=== 5. Cleaning up existing container if any ===" -ForegroundColor Cyan
podman rm -f mysql-db 2>$null

Write-Host "=== 6. Running MySQL container ===" -ForegroundColor Cyan
podman run -d --name mysql-db -p 3306:3306 -v mysql_data:/var/lib/mysql:Z -e MYSQL_ROOT_PASSWORD=admin123 -e MYSQL_DATABASE=my_database -e MYSQL_USER=admin123 -e MYSQL_PASSWORD=admin123 docker.io/library/mysql:latest

Write-Host "=== 7. Checking container status ===" -ForegroundColor Green
podman ps
