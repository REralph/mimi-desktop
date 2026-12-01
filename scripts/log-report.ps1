# Sums up Mimi's activity log (and crash log) into a short report: how often the app ran and whether it closed properly, errors, freezes, whether
# the phone link kept answering, which pages and features get used, and the health of the saved data. Read it to see what could be improved.
#
#   scripts\log-report.ps1              the last 7 days
#   scripts\log-report.ps1 -Days 30     the last 30 days
#   scripts\log-report.ps1 -Dir <folder>   a different data folder (the tests and demos use their own)
#
# The log holds names, times and counts only - never titles, dream text, notes, e-mail, job names, the pairing key or the phone's address.
param(
    [int]$Days = 7,
    [string]$Dir = (Join-Path $env:APPDATA 'a2-desktop')
)
$ErrorActionPreference = 'Stop'
$since = (Get-Date).AddDays(-$Days)
$activityFile = Join-Path $Dir 'activity.log'
$crashFile = Join-Path $Dir 'crash.log'
$allPages = @('CALENDAR', 'GYM', 'DREAMS', 'SKIN_CARE', 'LIFE', 'JOBS', 'PHONE')

function Out-Section([string]$title) { ''; "== $title" }

function Parse-Activity([string]$path) {
    $records = New-Object System.Collections.ArrayList
    if (-not (Test-Path $path)) { return $records }
    $head = [regex]'^(?<t>\d{4}-\d\d-\d\dT[\d:.]+) (?<lvl>INFO|WARN|ERROR) (?<kind>\S+)(?: (?<rest>.*))?$'
    $field = [regex]'\s+(?<k>\w+)=(?<v>"[^"]*"|\S+)'
    $current = $null
    foreach ($line in [System.IO.File]::ReadLines($path)) {
        $m = $head.Match($line)
        if ($m.Success) {
            $rest = $m.Groups['rest'].Value
            $fields = @{}
            foreach ($f in $field.Matches(' ' + $rest)) { $fields[$f.Groups['k'].Value] = $f.Groups['v'].Value.Trim('"') }
            $current = [pscustomobject]@{
                Time   = [datetime]::Parse($m.Groups['t'].Value)
                Level  = $m.Groups['lvl'].Value
                Kind   = $m.Groups['kind'].Value
                Detail = ($field.Replace(' ' + $rest, '')).Trim()
                Fields = $fields
                Stack  = New-Object System.Collections.ArrayList
            }
            [void]$records.Add($current)
        } elseif ($line.StartsWith('  ') -and $null -ne $current) {
            [void]$current.Stack.Add($line.Trim())
        }
    }
    return $records
}

"Mimi log report - the last $Days day(s), up to $(Get-Date -Format 'yyyy-MM-dd HH:mm')"
"Data folder: $Dir"

$all = Parse-Activity $activityFile
$recs = @($all | Where-Object { $_.Time -ge $since })
if (-not (Test-Path $activityFile)) {
    ''
    'No activity log yet (this version of Mimi has not been run, or the demo was used). Nothing to report.'
}
elseif ($recs.Count -eq 0) {
    ''
    "The activity log has no entries from the last $Days day(s)."
}
else {
    $first = ($recs | Select-Object -First 1).Time
    $last = ($recs | Select-Object -Last 1).Time
    "Log covers $($first.ToString('yyyy-MM-dd HH:mm')) to $($last.ToString('yyyy-MM-dd HH:mm')) ($($recs.Count) entries)"

    # ---- runs ----
    Out-Section 'Runs'
    $starts = @($recs | Where-Object { $_.Kind -eq 'start' -and $_.Detail -ne 'demo' })
    $clean = @($recs | Where-Object { $_.Kind -eq 'exit' -and $_.Detail -eq 'clean' })
    $crashExits = @($recs | Where-Object { $_.Kind -eq 'exit' -and $_.Detail -like 'closed after a crash*' })
    $unclean = @($recs | Where-Object { $_.Kind -eq 'lifecycle' -and $_.Detail -like 'previous run did not exit cleanly*' })
    "Starts: $($starts.Count)   closed properly: $($clean.Count)   closed after a crash: $($crashExits.Count)   found NOT closed properly at the next start: $($unclean.Count)"
    foreach ($u in $unclean) { "  ! the app was last seen alive at $($u.Fields['last_alive']) and then ended without closing (crash, freeze that was killed, or the PC switched off)" }
    # (2026-11-30) The exit guard: Mimi was still running 3 s after it said it was closing (Windows shutting down while the window was stuck), so it was ended on purpose.
    $forced = @($recs | Where-Object { $_.Kind -eq 'exit' -and $_.Detail -like 'still running after the shutdown hooks*' })
    if ($forced.Count -gt 0) {
        "  ! $($forced.Count) exit(s) had to be forced: Mimi was still running 3 s after it said it was closing"
        $forced | ForEach-Object { "    $($_.Time.ToString('MM-dd HH:mm:ss'))  waiting on: $((@($_.Stack) | Select-Object -First 3) -join '  //  ')" }
    }
    $uptimes = @($clean | ForEach-Object { [int]$_.Fields['uptime_s'] })
    if ($uptimes.Count -gt 0) {
        $avg = [math]::Round(($uptimes | Measure-Object -Average).Average / 60, 1)
        $max = [math]::Round(($uptimes | Measure-Object -Maximum).Maximum / 60, 1)
        "Time open per run: about $avg min on average, longest $max min"
    }

    # ---- errors ----
    Out-Section 'Errors'
    $errors = @($recs | Where-Object { $_.Level -eq 'ERROR' })
    if ($errors.Count -eq 0) { 'None.' }
    else {
        "$($errors.Count) error(s). By kind:"
        $errors | Group-Object Detail | Sort-Object Count -Descending | Select-Object -First 10 | ForEach-Object {
            $lastOne = ($_.Group | Select-Object -Last 1)
            "  $($_.Count) x $($_.Name)   (last $($lastOne.Time.ToString('MM-dd HH:mm')); $($lastOne.Fields['exception']))"
        }
    }
    if (Test-Path $crashFile) {
        $crashCount = @([System.IO.File]::ReadLines($crashFile) | Where-Object { $_ -match '^\[(\d{4}-\d\d-\d\dT[\d:.]+)\]' -and [datetime]::Parse($Matches[1]) -ge $since }).Count
        "crash.log: $crashCount entr$(if ($crashCount -eq 1) { 'y' } else { 'ies' }) in this period (full stack traces are there)"
    }

    # ---- freezes ----
    Out-Section 'Freezes (the window not responding for 3+ seconds)'
    $freezes = @($recs | Where-Object { $_.Kind -eq 'freeze' -and $_.Detail -like 'window not responding*' })
    $ended = @($recs | Where-Object { $_.Kind -eq 'freeze-ended' })
    if ($freezes.Count -eq 0) { 'None.' }
    else {
        $longest = ($ended | ForEach-Object { [double]$_.Fields['total_s'] } | Measure-Object -Maximum).Maximum
        "$($freezes.Count) freeze(s)$(if ($null -ne $longest) { ", longest $longest s" })"
        $freezes | ForEach-Object {
            $top = ($_.Stack | Where-Object { $_ -like 'com.example.a2desktop*' } | Select-Object -First 1)
            if (-not $top) { $top = ($_.Stack | Select-Object -First 1) }
            "  $($_.Time.ToString('MM-dd HH:mm:ss'))  stuck in: $top"
        } | Select-Object -First 10
    }
    $slow = @($recs | Where-Object { $_.Kind -eq 'slow-sync' })
    $mem = @($recs | Where-Object { $_.Kind -eq 'memory' })
    if ($slow.Count -gt 0) { "Slow phone syncs (over 5 s): $($slow.Count)" }
    if ($mem.Count -gt 0) { "Memory nearly full: $($mem.Count) time(s)" }

    # ---- the phone link ----
    Out-Section 'Phone link'
    $unreach = @($recs | Where-Object { $_.Kind -eq 'sync' -and $_.Detail -like 'phone unreachable*' })
    $reach = @($recs | Where-Object { $_.Kind -eq 'sync' -and $_.Detail -eq 'phone reachable' })
    "Went unreachable: $($unreach.Count) time(s)   came back: $($reach.Count) time(s)"
    $away = @($reach | Where-Object { $_.Fields.ContainsKey('was_away_min') } | ForEach-Object { [int]$_.Fields['was_away_min'] })
    if ($away.Count -gt 0) { "Longest time away before it answered again: $(($away | Measure-Object -Maximum).Maximum) min" }
    $reasons = $unreach | ForEach-Object { ($_.Detail -replace '^phone unreachable:\s*', '') }
    if ($reasons) { 'Reasons it gave:'; $reasons | Group-Object | Sort-Object Count -Descending | Select-Object -First 5 | ForEach-Object { "  $($_.Count) x $($_.Name)" } }
    # Why it could not be reached, from how the attempt failed (2026-11-27): "timed out" = asleep / off the Wi-Fi, "refused" = awake but Mimi's link is not running, "no route" = a VPN or no network.
    $kinds = @($unreach | ForEach-Object { if ($_.Detail -match '\[(timed out|refused|no route|blocked on this PC|network error)\]') { $Matches[1] } else { 'not recorded (older log lines)' } })
    if ($kinds.Count -gt 0) { 'By kind (timed out = asleep or off the Wi-Fi; refused = awake but its link is off; no route = no network; blocked on this PC = a VPN kill switch or firewall):'; $kinds | Group-Object | Sort-Object Count -Descending | ForEach-Object { "  $($_.Count) x $($_.Name)" } }
    # The phone telling the PC "I'm here", and the PC looking again at once (HelloListener / LinkController.nudge).
    $hellos = @($recs | Where-Object { $_.Kind -eq 'link' -and $_.Detail -eq 'hello from the phone' })
    $notFollowed = @($recs | Where-Object { $_.Kind -eq 'link' -and $_.Detail -eq 'hello not followed up' })
    $nudges = @($recs | Where-Object { $_.Kind -eq 'link' -and $_.Detail -like 'look now*' })
    $listener = @($recs | Where-Object { $_.Kind -eq 'link' -and $_.Detail -like 'hello listener*' })
    if ($listener.Count -gt 0) { $badListener = @($listener | Where-Object { $_.Detail -like '*could not start*' }); "Hello listener (the phone's I'm-here messages): started $($listener.Count - $badListener.Count) time(s), could not start $($badListener.Count) time(s)" }
    "The phone said it was here: $($hellos.Count) time(s)   (from a new address: $(@($hellos | Where-Object { $_.Fields['same_address'] -eq 'false' }).Count);  not followed up because the phone had gone again: $($notFollowed.Count))"
    if ($nudges.Count -gt 0) { "The PC looked at once ($($nudges.Count) time(s)), because:"; $nudges | ForEach-Object { $_.Fields['why'] } | Group-Object | Sort-Object Count -Descending | ForEach-Object { "  $($_.Count) x $($_.Name)" } }
    $waiting = @($recs | Where-Object { $_.Kind -eq 'sync' -and $_.Fields.ContainsKey('waiting') } | ForEach-Object { [int]$_.Fields['waiting'] })
    if ($waiting.Count -gt 0) { "Most changes waiting to reach the phone at once: $(($waiting | Measure-Object -Maximum).Maximum)" }
    $lastSync = ($recs | Where-Object { $_.Kind -eq 'sync' } | Select-Object -Last 1)
    if ($null -ne $lastSync) { "Last link event: $($lastSync.Time.ToString('MM-dd HH:mm'))  $($lastSync.Detail)" }

    # ---- usage ----
    Out-Section 'How the app is used'
    $pageEvents = @($recs | Where-Object { $_.Kind -eq 'page' })
    if ($pageEvents.Count -eq 0) { 'No page visits recorded.' }
    else {
        $secondsOn = @{}
        $visits = @{}
        for ($i = 0; $i -lt $pageEvents.Count; $i++) {
            $p = $pageEvents[$i]
            $name = $p.Detail
            $visits[$name] = 1 + [int]$visits[$name]
            $next = $recs | Where-Object { $_.Time -gt $p.Time -and ($_.Kind -eq 'page' -or $_.Kind -eq 'exit' -or $_.Kind -eq 'start') } | Select-Object -First 1
            $secs = 0
            if ($null -ne $next) { $secs = [math]::Min(($next.Time - $p.Time).TotalSeconds, 1800) }
            $secondsOn[$name] = $secs + [double]$secondsOn[$name]
        }
        'Page            visits   about (min)'
        $visits.GetEnumerator() | Sort-Object Value -Descending | ForEach-Object {
            '{0,-15} {1,6}   {2,8}' -f $_.Key, $_.Value, [math]::Round($secondsOn[$_.Key] / 60, 1)
        }
        $unused = @($allPages | Where-Object { -not $visits.ContainsKey($_) })
        if ($unused.Count -gt 0) { "Never opened in this period: $($unused -join ', ')" }
    }
    $actions = @($recs | Where-Object { $_.Kind -eq 'action' })
    if ($actions.Count -gt 0) { 'Features used:'; $actions | Group-Object Detail | Sort-Object Count -Descending | ForEach-Object { "  $($_.Count) x $($_.Name)" } }
}

# ---- the saved data ----
Out-Section 'Saved data'
$snapshot = Join-Path $Dir 'snapshot.json'
if (Test-Path $snapshot) {
    $age = (Get-Date) - (Get-Item $snapshot).LastWriteTime
    "Phone data last received: $((Get-Item $snapshot).LastWriteTime.ToString('yyyy-MM-dd HH:mm')) ($([math]::Round($age.TotalHours, 1)) h ago)"
    if ($age.TotalHours -gt 24) { '  ! more than a day old: the phone has not synced recently' }
} else { 'No phone data saved yet.' }
$outbox = Join-Path $Dir 'outbox.json'
if (Test-Path $outbox) {
    $o = Get-Item $outbox
    "Changes waiting for the phone (outbox.json): $($o.Length) bytes, last changed $($o.LastWriteTime.ToString('yyyy-MM-dd HH:mm'))"
}
foreach ($name in @('activity.log', 'crash.log')) {
    $p = Join-Path $Dir $name
    if (Test-Path $p) { "$name`: $([math]::Round((Get-Item $p).Length / 1024, 1)) KB" }
}
''
