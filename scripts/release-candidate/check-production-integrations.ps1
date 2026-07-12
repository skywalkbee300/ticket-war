param(
  [Parameter(Mandatory = $true)]
  [string]$EnvFile
)

$ErrorActionPreference = "Stop"
$Failures = New-Object System.Collections.Generic.List[string]

function Read-EnvFile {
  param([Parameter(Mandatory = $true)][string]$Path)

  if (-not (Test-Path $Path)) {
    throw "Production integration env file not found: $Path"
  }

  $values = @{}
  foreach ($line in Get-Content -Path $Path) {
    $trimmed = $line.Trim()
    if ($trimmed.Length -eq 0 -or $trimmed.StartsWith("#")) {
      continue
    }
    $separator = $trimmed.IndexOf("=")
    if ($separator -lt 1) {
      continue
    }
    $values[$trimmed.Substring(0, $separator).Trim()] = $trimmed.Substring($separator + 1).Trim()
  }
  return $values
}

function Require-Value {
  param(
    [Parameter(Mandatory = $true)][hashtable]$Values,
    [Parameter(Mandatory = $true)][string]$Key
  )

  $value = $Values[$Key]
  if ([string]::IsNullOrWhiteSpace($value) -or $value -match '^(change-this|replace-with|example)') {
    $Failures.Add("$Key must contain a non-placeholder value")
  }
}

function Require-TruePair {
  param(
    [Parameter(Mandatory = $true)][hashtable]$Values,
    [Parameter(Mandatory = $true)][string]$First,
    [Parameter(Mandatory = $true)][string]$Second
  )

  if (($Values[$First] -eq "true") -ne ($Values[$Second] -eq "true")) {
    $Failures.Add("$First and $Second must be enabled or disabled together")
  }
}

function Require-HttpsUrl {
  param(
    [Parameter(Mandatory = $true)][hashtable]$Values,
    [Parameter(Mandatory = $true)][string]$Key
  )

  Require-Value $Values $Key
  $uri = $null
  if (-not [Uri]::TryCreate($Values[$Key], [UriKind]::Absolute, [ref]$uri) `
      -or $uri.Scheme -ne "https" -or [string]::IsNullOrWhiteSpace($uri.Host)) {
    $Failures.Add("$Key must be a valid https URL")
  }
}

$values = Read-EnvFile -Path $EnvFile

Require-Value $values "PAYMENT_CHECKOUT_PROVIDER"
if ($values["PAYMENT_CHECKOUT_PROVIDER"] -ne "TICKET_WAR_LIVE") {
  $Failures.Add("PAYMENT_CHECKOUT_PROVIDER must be TICKET_WAR_LIVE")
}
Require-Value $values "PAYMENT_CHECKOUT_TOKEN_SECRET"
Require-Value $values "PAYMENT_WEBHOOK_SECRET"
Require-HttpsUrl $values "PAYMENT_CHECKOUT_LIVE_CHECKOUT_BASE_URL"
if ($values["PAYMENT_WEBHOOK_ENABLED"] -ne "true") {
  $Failures.Add("PAYMENT_WEBHOOK_ENABLED must be true")
}

if ($values["NOTIFICATION_EMAIL_ENABLED"] -ne "true") {
  $Failures.Add("NOTIFICATION_EMAIL_ENABLED must be true")
} else {
  Require-Value $values "MAIL_HOST"
  Require-Value $values "MAIL_USERNAME"
  Require-Value $values "MAIL_PASSWORD"
  Require-Value $values "NOTIFICATION_EMAIL_FROM"
  if ($values["MAIL_SMTP_STARTTLS_ENABLE"] -ne "true") {
    $Failures.Add("MAIL_SMTP_STARTTLS_ENABLE must be true when production email is enabled")
  }
  if ($values["MAIL_SMTP_AUTH"] -ne "true") {
    $Failures.Add("MAIL_SMTP_AUTH must be true when credential-based production email is enabled")
  }
}

Require-TruePair $values "TRAFFIC_CAPTCHA_ENABLED" "VITE_CAPTCHA_ENABLED"
if ($values["TRAFFIC_CAPTCHA_ENABLED"] -eq "true") {
  Require-Value $values "TRAFFIC_CAPTCHA_SECRET"
  Require-Value $values "VITE_CAPTCHA_SITE_KEY"
  Require-HttpsUrl $values "TRAFFIC_CAPTCHA_VERIFY_URL"
  if ($values["VITE_CAPTCHA_PROVIDER"] -notin @("hcaptcha", "recaptcha")) {
    $Failures.Add("VITE_CAPTCHA_PROVIDER must be hcaptcha or recaptcha")
  } else {
    $captchaUri = $null
    if ([Uri]::TryCreate($values["TRAFFIC_CAPTCHA_VERIFY_URL"], [UriKind]::Absolute, [ref]$captchaUri)) {
      if ($values["VITE_CAPTCHA_PROVIDER"] -eq "hcaptcha" `
          -and $captchaUri.Host -notin @("hcaptcha.com", "api.hcaptcha.com")) {
        $Failures.Add("hcaptcha frontend provider requires an hcaptcha.com verification URL")
      }
      if ($values["VITE_CAPTCHA_PROVIDER"] -eq "recaptcha" `
          -and ($captchaUri.Host -ne "www.google.com" `
            -or $captchaUri.AbsolutePath -ne "/recaptcha/api/siteverify")) {
        $Failures.Add("recaptcha frontend provider requires the Google reCAPTCHA siteverify URL")
      }
    }
  }
}

if ($Failures.Count -gt 0) {
  Write-Host "Production integration readiness failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host "Production integration readiness passed." -ForegroundColor Green
