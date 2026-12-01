#!/usr/bin/env bash
# Prepara una VM Ubuntu 22.04/24.04 (Azure, AWS EC2 o Google Compute Engine) para InspectFlow.
# Uso:  bash setup-vm.sh
set -euo pipefail

echo "==> Actualizando paquetes"
sudo apt-get update -y
sudo apt-get upgrade -y

echo "==> Instalando Docker y Docker Compose"
sudo apt-get install -y ca-certificates curl gnupg git ufw
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt-get update -y
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo usermod -aG docker "$USER"

echo "==> Memoria de intercambio (2 GB) para VMs pequeñas (1-2 GB RAM)"
if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 2G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
fi

echo "==> Firewall: SSH, HTTP y HTTPS"
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw --force enable

echo ""
echo "Listo. Cierre la sesión SSH y vuelva a entrar para usar 'docker' sin sudo."
echo "Luego: cd InspectFlow/deploy && cp .env.example .env && nano .env && docker compose up -d --build"
