{{- define "northstar.image" -}}
{{- $root := index . 0 -}}{{- $name := index . 1 -}}
{{- if $root.Values.image.registry -}}
{{ $root.Values.image.registry }}/northstar/{{ $name }}:{{ $root.Values.image.tag }}
{{- else -}}
northstar/{{ $name }}:{{ $root.Values.image.tag }}
{{- end -}}
{{- end -}}

{{- define "northstar.labels" -}}
app.kubernetes.io/part-of: northstar
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ .Chart.Name }}-{{ .Chart.Version }}
{{- end -}}
