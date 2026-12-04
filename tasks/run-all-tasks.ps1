#!/usr/bin/env pwsh
# Script to run all admin panel completion tasks via OpenCode

Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "POS Admin Panel - Completion Tasks" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""

$tasksDir = "c:\Users\user\Desktop\source\tasks"
Set-Location "c:\Users\user\Desktop\source"

# Check if OpenCode is available
$opencodeExists = Get-Command opencode -ErrorAction SilentlyContinue
if (-not $opencodeExists) {
    Write-Host "❌ OpenCode CLI not found!" -ForegroundColor Red
    Write-Host "Install OpenCode first: https://github.com/inference-labs-inc/opencode" -ForegroundColor Yellow
    exit 1
}

Write-Host "📋 Found 5 tasks to complete:" -ForegroundColor Green
Write-Host "  0. Scope Verification (scope.md compliance) - RUN FIRST"
Write-Host "  1. Endpoint Count Audit"
Write-Host "  2. E2E Tests (Playwright)"
Write-Host "  3. Worker CPU Measurement"
Write-Host "  4. Acceptance Criteria Verification"
Write-Host ""

# Option 1: Queue all tasks at once
Write-Host "🚀 Queueing all tasks to OpenCode..." -ForegroundColor Cyan
Write-Host ""

$tasks = @(
    "task-0-scope-verification.md",
    "task-1-endpoint-audit.md",
    "task-2-e2e-tests.md",
    "task-3-worker-cpu-measurement.md",
    "task-4-acceptance-criteria.md"
)

foreach ($task in $tasks) {
    $taskPath = Join-Path $tasksDir $task
    if (Test-Path $taskPath) {
        Write-Host "  ✓ Queueing: $task" -ForegroundColor Green
        opencode run $taskPath
    } else {
        Write-Host "  ✗ Missing: $task" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "Tasks Queued Successfully!" -ForegroundColor Green
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "📊 Expected Deliverables:" -ForegroundColor Yellow
Write-Host "  - tasks/task-0-results.md (scope verification)"
Write-Host "  - tasks/task-1-results.md"
Write-Host "  - tasks/task-2-results.md"
Write-Host "  - tasks/task-3-results.md"
Write-Host "  - tasks/task-4-results.md"
Write-Host ""
Write-Host "💡 Monitor progress in OpenCode CLI or dashboard" -ForegroundColor Cyan
