$ErrorActionPreference = "Stop"
. "$PSScriptRoot\gemini-proxy.ps1"

function Assert($condition, $message) {
    if (-not $condition) { throw $message }
}

$quiz = '{"type":"meaning","question":"feature","hint":"","choices":["결함","실패","생물","특성"]}' | ConvertFrom-Json
Assert (Test-QuizRequest $quiz) "Valid quiz rejected"
$badQuiz = '{"type":"meaning","question":"feature","hint":"","choices":["one"]}' | ConvertFrom-Json
Assert (-not (Test-QuizRequest $badQuiz)) "Invalid quiz accepted"

function Invoke-RestMethod {
    param($Uri, $Method, $Headers, $ContentType, $Body, $TimeoutSec)
    $script:requestBody = [System.Text.Encoding]::UTF8.GetString($Body) | ConvertFrom-Json
    $script:requestUri = $Uri
    $script:requestHeaders = $Headers
    return @{ candidates = @(@{ finishReason = "STOP"; content = @{ parts = @(@{ text = '{"answer":4}' }) } }) }
}

$env:GEMINI_API_KEY = "test-key"
Assert ((Get-Answer $quiz) -eq 4) "Valid response rejected"
Assert ($script:requestBody.generationConfig.responseJsonSchema.properties.answer.enum.Count -eq 5) "Answer schema missing"
Assert ($script:requestBody.contents[0].parts[0].text -match 'feature') "Quiz missing from Gemini request"
Assert ($script:requestUri -match '^https://generativelanguage\.googleapis\.com/') "Incorrect API host"
Assert ($script:requestHeaders["x-goog-api-key"] -eq "test-key") "Gemini key header missing"

function Invoke-RestMethod {
    param($Uri, $Method, $Headers, $ContentType, $Body, $TimeoutSec)
    return @{ candidates = @(@{ finishReason = "STOP"; content = @{ parts = @(@{ text = '{"answer":9}' }) } }) }
}
$rejected = $false
try { $null = Get-Answer $quiz } catch { $rejected = $true }
Assert $rejected "Out-of-range answer accepted"
function Invoke-RestMethod {
    param($Uri, $Method, $Headers, $ContentType, $Body, $TimeoutSec)
    return @{ candidates = @(@{ finishReason = "MAX_TOKENS"; content = @{ parts = @(@{ text = '{"answer":4}' }) } }) }
}
$rejected = $false
try { $null = Get-Answer $quiz } catch { $rejected = $true }
Assert $rejected "Incomplete response accepted"
function Invoke-RestMethod {
    param($Uri, $Method, $Headers, $TimeoutSec)
    if ($Uri -notmatch '^https://en\.wiktionary\.org/w/api\.php') { throw "Unexpected dictionary host" }
    $korean = [string]([char]0xD2B9) + [char]0xC9D5
    $wikitext = "==English==`n====Translations====`n* Korean: {{t+|ko|$korean}}`n==French==`n* Korean: {{t|ko|$korean}}"
    return @{ query = @{ pages = @(@{ revisions = @(@{ slots = @{ main = @{ content = $wikitext } } }) }) } }
}
$meanings = @(Get-DictionaryMeanings "feature")
Assert ($meanings.Count -eq 1) "Dictionary translations not extracted or deduplicated"
Assert ($meanings[0] -eq ([string]([char]0xD2B9) + [char]0xC9D5)) "Incorrect dictionary meaning"
$rejected = $false
try { $null = Get-DictionaryMeanings "feature`n==French==" } catch { $rejected = $true }
Assert $rejected "Invalid dictionary input accepted"
Write-Host "Proxy tests passed."
