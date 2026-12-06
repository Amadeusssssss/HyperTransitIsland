param(
    [string]$Device = "192.168.31.206:32779",
    [double]$StepMeters = 45.0,
    [int]$IntervalMs = 700,
    [string]$CaptureFile = "",
    [int]$MaxPoints = 350
)

$OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) { throw "adb not found at $adb" }

& $adb connect $Device | Out-Null

function Invoke-Adb {
    param([string[]]$CmdArgs)
    & $adb -s $Device @CmdArgs
}

function Convert-Gcj02ToWgs84 {
    param([double]$Lon, [double]$Lat)
    $a = 6378245.0
    $ee = 0.00669342162296594323
    if ($Lon -lt 72.004 -or $Lon -gt 137.8347 -or $Lat -lt 0.8293 -or $Lat -gt 55.8271) {
        return @($Lon, $Lat)
    }
    $x = $Lon - 105.0
    $y = $Lat - 35.0
    $dLat = -100.0 + 2.0 * $x + 3.0 * $y + 0.2 * $y * $y + 0.1 * $x * $y + 0.2 * [Math]::Sqrt([Math]::Abs($x)) +
        (20.0 * [Math]::Sin(6.0 * $x * [Math]::PI) + 20.0 * [Math]::Sin(2.0 * $x * [Math]::PI)) * 2.0 / 3.0 +
        (20.0 * [Math]::Sin($y * [Math]::PI) + 40.0 * [Math]::Sin($y / 3.0 * [Math]::PI)) * 2.0 / 3.0 +
        (160.0 * [Math]::Sin($y / 12.0 * [Math]::PI) + 320.0 * [Math]::Sin($y * [Math]::PI / 30.0)) * 2.0 / 3.0
    $dLon = 300.0 + $x + 2.0 * $y + 0.1 * $x * $x + 0.1 * $x * $y + 0.1 * [Math]::Sqrt([Math]::Abs($x)) +
        (20.0 * [Math]::Sin(6.0 * $x * [Math]::PI) + 20.0 * [Math]::Sin(2.0 * $x * [Math]::PI)) * 2.0 / 3.0 +
        (20.0 * [Math]::Sin($x * [Math]::PI) + 40.0 * [Math]::Sin($x / 3.0 * [Math]::PI)) * 2.0 / 3.0 +
        (150.0 * [Math]::Sin($x / 12.0 * [Math]::PI) + 300.0 * [Math]::Sin($x / 30.0 * [Math]::PI)) * 2.0 / 3.0
    $radLat = $Lat / 180.0 * [Math]::PI
    $magic = [Math]::Sin($radLat)
    $magic = 1.0 - $ee * $magic * $magic
    $sqrtMagic = [Math]::Sqrt($magic)
    $dLat = ($dLat * 180.0) / (($a * (1.0 - $ee)) / ($magic * $sqrtMagic) * [Math]::PI)
    $dLon = ($dLon * 180.0) / ($a / $sqrtMagic * [Math]::Cos($radLat) * [Math]::PI)
    return @(($Lon - $dLon), ($Lat - $dLat))
}

function Get-DistanceMeters {
    param([double]$Lon1, [double]$Lat1, [double]$Lon2, [double]$Lat2)
    $r = 6371000.0
    $p1 = $Lat1 * [Math]::PI / 180.0
    $p2 = $Lat2 * [Math]::PI / 180.0
    $dp = ($Lat2 - $Lat1) * [Math]::PI / 180.0
    $dl = ($Lon2 - $Lon1) * [Math]::PI / 180.0
    $a = [Math]::Sin($dp / 2) * [Math]::Sin($dp / 2) +
        [Math]::Cos($p1) * [Math]::Cos($p2) * [Math]::Sin($dl / 2) * [Math]::Sin($dl / 2)
    return 2.0 * $r * [Math]::Asin([Math]::Min(1.0, [Math]::Sqrt($a)))
}

function Add-Coord {
    param([System.Collections.Generic.List[double[]]]$List, $Coord)
    if ($null -eq $Coord) { return }
    $lonRaw = if ($null -ne $Coord.lon) { $Coord.lon } elseif ($null -ne $Coord.lng) { $Coord.lng } else { $Coord.x }
    $latRaw = if ($null -ne $Coord.lat) { $Coord.lat } else { $Coord.y }
    if ($null -eq $lonRaw -or $null -eq $latRaw) { return }
    $lon = [double]$lonRaw
    $lat = [double]$latRaw
    if ($lon -lt 70 -or $lon -gt 140 -or $lat -lt 10 -or $lat -gt 60) { return }
    if ($List.Count -gt 0) {
        $last = $List[$List.Count - 1]
        if ([Math]::Abs($last[0] - $lon) -lt 1e-6 -and [Math]::Abs($last[1] - $lat) -lt 1e-6) { return }
    }
    $List.Add(@($lon, $lat))
}

function Extract-PlanPoints {
    param([string]$JsonlPath)
    $planObj = $null
    $lines = Get-Content -Path $JsonlPath -Encoding UTF8
    for ($i = $lines.Count - 1; $i -ge 0; $i--) {
        $line = $lines[$i]
        if ([string]::IsNullOrWhiteSpace($line)) { continue }
        try {
            $frame = $line | ConvertFrom-Json
            if ($frame.biz -ne 113) { continue }
            $datas = $frame.payload | ConvertFrom-Json
            $arr = $datas.datas | ConvertFrom-Json
            foreach ($item in $arr) {
                if ($item.type -eq 24 -and $null -ne $item.data.segmentlist) {
                    $planObj = $item.data
                    break
                }
            }
            if ($null -ne $planObj) { break }
        } catch {}
    }
    if ($null -eq $planObj) { throw "No type 24 plan found in $JsonlPath" }

    $pts = [System.Collections.Generic.List[double[]]]::new()
    Add-Coord $pts $planObj.spoi.coord
    foreach ($seg in $planObj.segmentlist) {
        if ($null -ne $seg.walk -and $null -ne $seg.walk.infolist) {
            foreach ($w in $seg.walk.infolist) {
                Add-Coord $pts $w.coord
                Add-Coord $pts $w
            }
        }
        Add-Coord $pts $seg.on_station.coord
        if ($null -ne $seg.driver_coord_list.xs -and $null -ne $seg.driver_coord_list.ys) {
            $xs = "$($seg.driver_coord_list.xs)".Split(',')
            $ys = "$($seg.driver_coord_list.ys)".Split(',')
            $n = [Math]::Min($xs.Count, $ys.Count)
            for ($k = 0; $k -lt $n; $k++) {
                Add-Coord $pts ([pscustomobject]@{ lon = $xs[$k].Trim(); lat = $ys[$k].Trim() })
            }
        }
        if ($null -ne $seg.via_st_list) {
            foreach ($st in $seg.via_st_list) { Add-Coord $pts $st.coord }
        }
        Add-Coord $pts $seg.off_station.coord
        if ($null -ne $seg.outport -and $null -ne $seg.outport.coord) {
            Add-Coord $pts $seg.outport.coord
        }
    }
    if ($null -ne $planObj.endwalk -and $null -ne $planObj.endwalk.infolist) {
        foreach ($w in $planObj.endwalk.infolist) {
            Add-Coord $pts $w.coord
            Add-Coord $pts $w
        }
    }
    Add-Coord $pts $planObj.epoi.coord
    return ,$pts
}

function Interpolate-Route {
    param([System.Collections.Generic.List[double[]]]$GcjPoints, [double]$StepM, [int]$Cap)
    $wgs = [System.Collections.Generic.List[double[]]]::new()
    foreach ($p in $GcjPoints) {
        $wgs.Add((Convert-Gcj02ToWgs84 $p[0] $p[1]))
    }
    $dense = [System.Collections.Generic.List[double[]]]::new()
    for ($i = 0; $i -lt $wgs.Count; $i++) {
        $cur = $wgs[$i]
        $dense.Add($cur)
        if ($i + 1 -lt $wgs.Count) {
            $nxt = $wgs[$i + 1]
            $dist = Get-DistanceMeters $cur[0] $cur[1] $nxt[0] $nxt[1]
            $steps = [Math]::Floor($dist / $StepM)
            for ($s = 1; $s -lt $steps; $s++) {
                $t = $s / [double]$steps
                $dense.Add(@(($cur[0] + ($nxt[0] - $cur[0]) * $t), ($cur[1] + ($nxt[1] - $cur[1]) * $t)))
            }
        }
    }
    if ($dense.Count -le $Cap) { return ,$dense }
    $sampled = [System.Collections.Generic.List[double[]]]::new()
    for ($i = 0; $i -lt $Cap; $i++) {
        $idx = [int][Math]::Round($i * ($dense.Count - 1) / [double]($Cap - 1))
        $sampled.Add($dense[$idx])
    }
    return ,$sampled
}

if ([string]::IsNullOrWhiteSpace($CaptureFile)) {
    Write-Host "Dumping latest capture from Amap..."
    $dumpOut = Invoke-Adb @("shell", "am", "broadcast", "-a", "io.github.amadeusssssss.hypertransit.AMAP_PROBE", "-p", "com.autonavi.minimap", "--es", "transit", "dump") | Out-String
    if ($dumpOut -match 'dump\|ok\|([^|]+)\|') {
        $remotePath = $Matches[1].Trim()
        $CaptureFile = Join-Path $env:TEMP "ht_auto_drive_capture.jsonl"
        Invoke-Adb @("pull", $remotePath, $CaptureFile) | Out-Null
    } else {
        throw "Failed to dump capture from Amap: $dumpOut"
    }
}

$rawPts = Extract-PlanPoints $CaptureFile
$route = Interpolate-Route $rawPts $StepMeters $MaxPoints
Write-Host "Extracted $($rawPts.Count) plan anchors -> $($route.Count) WGS-84 GPS steps (interval=${IntervalMs}ms)"

try {
    Invoke-Adb @("shell", "am", "broadcast", "-a", "io.github.amadeusssssss.hypertransit.AMAP_PROBE", "-p", "com.autonavi.minimap", "--es", "transit", "mock_allow", "--ez", "on", "true") | Out-Null
    Invoke-Adb @("shell", "appops", "set", "com.android.shell", "android:mock_location", "allow") | Out-Null
    Invoke-Adb @("shell", "cmd", "location", "providers", "remove-test-provider", "gps") 2>$null | Out-Null
    Invoke-Adb @("shell", "cmd", "location", "providers", "add-test-provider", "gps", "--supportsSpeed", "--supportsBearing") | Out-Null
    Invoke-Adb @("shell", "cmd", "location", "providers", "set-test-provider-enabled", "gps", "true") | Out-Null

    for ($i = 0; $i -lt $route.Count; $i++) {
        $lon = [Math]::Round($route[$i][0], 6)
        $lat = [Math]::Round($route[$i][1], 6)
        Invoke-Adb @("shell", "cmd", "location", "providers", "set-test-provider-location", "gps", "--location", "$lat,$lon", "--accuracy", "5") | Out-Null
        if ($i % 10 -eq 0 -or $i -eq $route.Count - 1) {
            Write-Host ("[{0}/{1}] -> {2},{3}" -f ($i + 1), $route.Count, $lat, $lon)
        }
        Start-Sleep -Milliseconds $IntervalMs
    }
} finally {
    Write-Host "Cleaning up test GPS provider and disabling mock_allow..."
    Invoke-Adb @("shell", "cmd", "location", "providers", "set-test-provider-enabled", "gps", "false") 2>$null | Out-Null
    Invoke-Adb @("shell", "cmd", "location", "providers", "remove-test-provider", "gps") 2>$null | Out-Null
    Invoke-Adb @("shell", "am", "broadcast", "-a", "io.github.amadeusssssss.hypertransit.AMAP_PROBE", "-p", "com.autonavi.minimap", "--es", "transit", "mock_allow", "--ez", "on", "false") | Out-Null
}

Write-Host "=== AMAP logs after auto-drive ==="
Invoke-Adb @("shell", "am", "broadcast", "-a", "io.github.amadeusssssss.hypertransit.AMAP_PROBE", "-p", "com.autonavi.minimap", "--es", "transit", "log", "--ei", "max", "100")
