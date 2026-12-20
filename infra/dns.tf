# DNS: o domínio .com.br é registrado no Registro.br, que aponta para os name servers desta zona
# (output "name_servers"). Daí em diante, todos os registros ficam aqui.
#
#   <domínio> e www  → front-end (Amplify, ver frontend.tf)
#   api.<domínio>    → load balancer da API. O navegador não chama este endereço: só o servidor do
#                      Next.js (rewrites de /api/*). O subdomínio existe para a conexão ter HTTPS válido.

locals {
  api_domain = "api.${var.domain_name}"
}

resource "aws_route53_zone" "main" {
  name = var.domain_name
}

resource "aws_acm_certificate" "api" {
  domain_name       = local.api_domain
  validation_method = "DNS"

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_route53_record" "api_cert_validation" {
  for_each = {
    for option in aws_acm_certificate.api.domain_validation_options : option.domain_name => {
      name   = option.resource_record_name
      record = option.resource_record_value
      type   = option.resource_record_type
    }
  }

  zone_id         = aws_route53_zone.main.zone_id
  name            = each.value.name
  type            = each.value.type
  records         = [each.value.record]
  ttl             = 300
  allow_overwrite = true
}

# Espera a validação: só termina depois que o Registro.br já aponta para a zona
resource "aws_acm_certificate_validation" "api" {
  certificate_arn         = aws_acm_certificate.api.arn
  validation_record_fqdns = [for record in aws_route53_record.api_cert_validation : record.fqdn]
}

resource "aws_route53_record" "api" {
  zone_id = aws_route53_zone.main.zone_id
  name    = local.api_domain
  type    = "A"

  alias {
    name                   = aws_lb.api.dns_name
    zone_id                = aws_lb.api.zone_id
    evaluate_target_health = true
  }
}
