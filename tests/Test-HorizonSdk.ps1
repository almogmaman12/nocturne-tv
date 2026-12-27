$ErrorActionPreference = 'Stop'
$tool = Join-Path $PSScriptRoot '..\sdk\Horizon.ps1'
$examples = Join-Path $PSScriptRoot '..\examples'
$folder = Join-Path $PSScriptRoot ("..\build\sdk-test-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $folder | Out-Null
$first = Join-Path $folder 'one.json'
$next = Join-Path $folder 'two.json'
$template = Join-Path $examples 'twilight.horizon.json'
function Assert-HorizonRejected([string[]]$command) {
    try { & $tool -Arguments $command }
    catch {
        if ($_.Exception.Message -eq 'Extension check failed.') { return }
        throw
    }
    throw "Accepted invalid command $command"
}
& $tool -Arguments (@('check') + (Get-ChildItem $examples -Filter '*.horizon.json').FullName)
& $tool -Arguments @('new',$template,'fixture.theme',$first)
$hash = (Get-FileHash $first).Hash
Assert-HorizonRejected @('new',$template,'fixture.other',$first)
if ((Get-FileHash $first).Hash -ne $hash) { throw 'Template creation overwrote a file.' }
$data = Get-Content -Raw -Encoding UTF8 $first | ConvertFrom-Json
$data.version = 2
[IO.File]::WriteAllText($next,($data | ConvertTo-Json -Depth 10),[Text.UTF8Encoding]::new($false))
& $tool -Arguments @('upgrade',$first,$next)
Assert-HorizonRejected @('upgrade',$next,$first)
Assert-HorizonRejected @('check',$first,$next)
[IO.File]::WriteAllBytes($next,[byte[]](0xff,0xfe))
Assert-HorizonRejected @('check',$next)
$catalog = Join-Path $folder 'catalog.json'
& $tool -Arguments (@('catalog',$catalog) + (Get-ChildItem $examples -Filter '*.horizon.json').FullName)
& $tool -Arguments @('check-catalog',$catalog)
Assert-HorizonRejected @('catalog',$catalog,$template)
Assert-HorizonRejected @('check-catalog',$template)
$image = Get-ChildItem (Join-Path $PSScriptRoot '..\app\src\main\res') -Recurse -Filter 'lucent_tideline.jpg' | Select-Object -First 1
if ($image) {
    $preview=Join-Path $folder 'preview.json'
    & $tool -Arguments @('screenshot',$template,$image.FullName,$preview)
    & $tool -Arguments @('check',$preview)
    $encoded=Get-Content -Raw -Encoding UTF8 $preview | ConvertFrom-Json
    if (!$encoded.screenshot.rgb565 -or $encoded.minLauncherBuild -lt 51) {throw 'Missing or incompatible preview.'}
}
Write-Output 'Offline Horizon SDK fixtures passed'
