param(
    [Parameter(Mandatory = $true)]
    [ValidateRange(1, [long]::MaxValue)]
    [long]$UserId,

    [ValidateRange(1, 900)]
    [int]$ExpirationSeconds = 900,

    [string]$Issuer = "comments-mentions"
)

$ErrorActionPreference = "Stop"

$privateKeyPath = Join-Path $PSScriptRoot "keys/private.pem"

if (-not (Test-Path $privateKeyPath)) {
    throw "RSA private key not found: $privateKeyPath"
}

function ConvertTo-Base64Url {
    param(
        [byte[]]$Bytes
    )

    return [Convert]::ToBase64String($Bytes).
        TrimEnd('=').
        Replace('+', '-').
        Replace('/', '_')
}

# JWT header
$header = @{
    alg = "RS256"
    typ = "JWT"
}

# Generate timestamps
$issuedAt = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$expiresAt = $issuedAt + $ExpirationSeconds

# JWT payload
$payload = @{
    sub = $UserId.ToString()
    iss = $Issuer
    iat = $issuedAt
    exp = $expiresAt
}

# Convert header and payload into JSON
$headerJson = $header | ConvertTo-Json -Compress
$payloadJson = $payload | ConvertTo-Json -Compress

# Base64Url encode header and payload
$encodedHeader = ConvertTo-Base64Url `
    ([System.Text.Encoding]::UTF8.GetBytes($headerJson))

$encodedPayload = ConvertTo-Base64Url `
    ([System.Text.Encoding]::UTF8.GetBytes($payloadJson))

# Combine header and payload
$signingInput = "$encodedHeader.$encodedPayload"

# Load RSA private key
$rsa = [System.Security.Cryptography.RSA]::Create()

try {

    $privateKey = Get-Content $privateKeyPath -Raw

    $rsa.ImportFromPem($privateKey)

    # Sign using RSA and SHA-256
    $signature = $rsa.SignData(
        [System.Text.Encoding]::UTF8.GetBytes($signingInput),
        [System.Security.Cryptography.HashAlgorithmName]::SHA256,
        [System.Security.Cryptography.RSASignaturePadding]::Pkcs1
    )

    # Encode signature
    $encodedSignature = ConvertTo-Base64Url $signature

    # Generate final JWT
    $token = "$signingInput.$encodedSignature"

    Write-Output $token

}
finally {

    $rsa.Dispose()

}