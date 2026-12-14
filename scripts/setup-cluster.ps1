# Crea el cluster local con kind, instala ArgoCD y registra las apps de dev y prod.
# Uso (desde la raiz del repo):  .\scripts\setup-cluster.ps1

$ErrorActionPreference = "Stop"

# 1. Cluster
if ((kind get clusters) -notcontains "actividad3") {
    kind create cluster --config k8s/kind-config.yaml --wait 120s
}
kubectl config use-context kind-actividad3

# 2. ArgoCD
kubectl create namespace argocd --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -n argocd --server-side --force-conflicts -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml
kubectl -n argocd rollout status deployment/argocd-server --timeout=300s

# 3. Exponer la interfaz de ArgoCD en https://localhost:8443
kubectl -n argocd patch svc argocd-server --type merge -p '{\"spec\":{\"type\":\"NodePort\",\"ports\":[{\"name\":\"https\",\"port\":443,\"targetPort\":8080,\"nodePort\":30443}]}}'

# 4. Revisar el repo cada 60 segundos (por defecto son 3 minutos)
kubectl -n argocd patch configmap argocd-cm --type merge -p '{\"data\":{\"timeout.reconciliation\":\"60s\"}}'
kubectl -n argocd rollout restart statefulset/argocd-application-controller

# 5. Aplicaciones
kubectl apply -f argocd/

# Contrasena inicial del usuario admin
$pass = kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}"
$pass = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($pass))
Write-Host "ArgoCD: https://localhost:8443  usuario: admin  clave: $pass"
Write-Host "DEV:  http://localhost:8081   PROD: http://localhost:8082"
