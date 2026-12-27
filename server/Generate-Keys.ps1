$ErrorActionPreference = "Stop"

$keyDirectory = Join-Path $PSScriptRoot "keys"

$privateKeyPath = Join-Path $keyDirectory "private.pem"
$publicKeyPath = Join-Path $keyDirectory "public.pem"

# Prevent accidental key replacement
if ((Test-Path $privateKeyPath) -or
    (Test-Path $publicKeyPath)) {

    throw "RSA keys already exist. Remove them manually if rotation is required."
}

# Create keys directory
New-Item `
    -ItemType Directory `
    -Path $keyDirectory `
    -Force | Out-Null

# Generate RSA key pair
$rsa = [System.Security.Cryptography.RSA]::Create(3072)

try {

    # Export private key in PKCS#8 PEM format
    $privateKey = $rsa.ExportPkcs8PrivateKeyPem()

    # Export public key in X.509 PEM format
    $publicKey = $rsa.ExportSubjectPublicKeyInfoPem()

    # Write private key
    [System.IO.File]::WriteAllText(
        $privateKeyPath,
        $privateKey
    )

    # Write public key
    [System.IO.File]::WriteAllText(
        $publicKeyPath,
        $publicKey
    )

    Write-Host "RSA keys generated successfully." -ForegroundColor Green

    Write-Host "Private key: $privateKeyPath"
    Write-Host "Public key:  $publicKeyPath"

} finally {

    $rsa.Dispose()
}