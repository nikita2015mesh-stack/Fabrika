function Get-VersionCode([string]$Tag) {
    if ($Tag -cnotmatch '^v(0|[1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})$') {
        throw "Expected vMAJOR.MINOR.PATCH (minor and patch <= 999): $Tag"
    }
    $code = [long]$Matches[1] * 1000000 + [int]$Matches[2] * 1000 + [int]$Matches[3]
    if ($code -lt 17000 -or $code -gt 2100000000) { throw "Unsupported versionCode $code" }
    return $code
}
