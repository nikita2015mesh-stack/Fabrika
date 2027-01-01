param([Parameter(Mandatory, Position=0)][string]$Version)
$ErrorActionPreference = 'Stop'
function Invoke-CheckedGit {
    $result = & git @args
    if ($LASTEXITCODE) { throw "git $args failed" }
    return $result
}
Push-Location -LiteralPath $PSScriptRoot
try {
    . ./.github/Version.ps1
    $tag = 'v' + ($Version -creplace '^v','')
    $code = Get-VersionCode $tag
    if (Invoke-CheckedGit status --porcelain) { throw 'Commit or stash changes first.' }
    if ((Invoke-CheckedGit remote get-url --push origin) -notmatch '^(https://github\.com/|git@github\.com:)nikita2015mesh-stack/Fabrika(\.git)?$') { throw 'Unexpected origin' }
    Invoke-CheckedGit fetch --tags origin
    if ((Invoke-CheckedGit branch --show-current) -cne 'main' -or
        (Invoke-CheckedGit rev-parse HEAD) -ne (Invoke-CheckedGit rev-parse origin/main)) {
        throw 'Push or synchronize main first.'
    }
    foreach ($old in (Invoke-CheckedGit tag --list 'v*')) {
        if ($old -ceq $tag) { throw "$tag already exists" }
        if ($old -cmatch '^v[0-9]+\.[0-9]+\.[0-9]+$' -and [version]$old.Substring(1) -ge [version]$tag.Substring(1)) {
            throw "Version must be newer than $old"
        }
    }
    Invoke-CheckedGit tag -a $tag -m "Fabrika $tag"
    Invoke-CheckedGit push origin "refs/tags/$tag"
    Write-Host "$tag (versionCode $code) https://github.com/nikita2015mesh-stack/Fabrika/actions"
} finally { Pop-Location }
