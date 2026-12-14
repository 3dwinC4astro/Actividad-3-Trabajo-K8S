{{/* Nombre base de los recursos: el nombre del release */}}
{{- define "microservicio.fullname" -}}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/* Etiquetas que usa el Service para encontrar los pods */}}
{{- define "microservicio.selectorLabels" -}}
app.kubernetes.io/name: {{ .Chart.Name }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/* Etiquetas comunes de todos los recursos */}}
{{- define "microservicio.labels" -}}
{{ include "microservicio.selectorLabels" . }}
app.kubernetes.io/version: {{ .Values.image.tag | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
environment: {{ .Values.config.environment | quote }}
{{- end }}
