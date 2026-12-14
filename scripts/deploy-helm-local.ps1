# Despliegue manual con Helm (sin ArgoCD), para probar la imagen y el chart.
# Construye la imagen, la carga en kind y la instala en el namespace pdf-local.
# Uso (desde la raiz del repo):  .\scripts\deploy-helm-local.ps1

$ErrorActionPreference = "Stop"

docker build -t pdf-compressor:local app
kind load docker-image pdf-compressor:local --name actividad3

# Se usan los values por defecto y se cambian algunos con --set
helm upgrade --install pdf-compressor helm/microservicio `
    --kube-context kind-actividad3 `
    --namespace pdf-local --create-namespace `
    --set image.repository=pdf-compressor `
    --set image.tag=local `
    --set image.pullPolicy=Never `
    --set config.environment=local `
    --wait --timeout 180s

kubectl --context kind-actividad3 -n pdf-local get pods,svc

Write-Host "Abriendo port-forward en http://localhost:8090 (Ctrl+C para cerrar)"
kubectl --context kind-actividad3 -n pdf-local port-forward svc/pdf-compressor 8090:80
