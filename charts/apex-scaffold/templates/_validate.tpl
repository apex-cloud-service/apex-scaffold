{{/*
  values 校验（BE-073 S5）
  ------------------------------------------------------------------
  在渲染开始前拒绝不安全/不可复现的取值：
    · image.tag 为空或为 latest —— 回滚无法定位版本
    · image.registry 为空     —— 会隐式落到 docker.io 公共库
  校验失败直接 fail，避免「渲染成功但部署不可追溯」。
*/}}
{{- define "apex-scaffold.validate" -}}
{{- $tag := .Values.image.tag | default "" -}}
{{- if or (eq $tag "") (eq $tag "latest") -}}
{{- fail (printf "image.tag 不允许为空或 latest（当前值：%q）。请使用 Git SHA 或语义化版本，例如 helm install ... --set image.tag=$(git rev-parse --short HEAD)" $tag) -}}
{{- end -}}
{{- $registry := .Values.image.registry | default "" -}}
{{- if eq $registry "" -}}
{{- fail "image.registry 不能为空" -}}
{{- end -}}
{{- if .Values.networkPolicy.enabled -}}
{{- $infraNamespace := .Values.networkPolicy.infraNamespace | default "" -}}
{{- $infraCidrs := .Values.networkPolicy.infraCidrs | default list -}}
{{- if and (eq $infraNamespace "") (eq (len $infraCidrs) 0) -}}
{{- fail "networkPolicy 启用时必须配置 infraNamespace 或 infraCidrs（禁止仅按端口放行任意地址）" -}}
{{- end -}}
{{- end -}}
{{- end -}}