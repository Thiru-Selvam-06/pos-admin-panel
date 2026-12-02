#!/usr/bin/env pwsh
# Script to commit and push all files to GitHub
# Run this manually: .\push-to-github.ps1

Set-Location "c:\Users\user\Desktop\source"

Write-Host "Committing 655 staged files..." -ForegroundColor Cyan
git commit -m "Initial commit: Complete POS Admin Panel

- Backend API with 8 routes (auth, businesses, subscriptions, payments, reports, media, settings, activity)
- Admin Web Interface (React + TypeScript + Firebase Auth + TanStack Query)
- Android Kit with Kotlin source
- 353 passing unit tests (167 API + 140 functions + 46 web)
- OpenAPI contract with 24 endpoints
- Firebase Auth emulator integration
- Cloudflare Worker for serverless backend
- Complete documentation and blueprints"

if ($LASTEXITCODE -eq 0) {
    Write-Host "Pushing to GitHub..." -ForegroundColor Cyan
    git push -u origin master
    
    if ($LASTEXITCODE -eq 0) {
        Write-Host "`n✅ Successfully pushed all files to GitHub!" -ForegroundColor Green
        Write-Host "Repository: https://github.com/Thiru-Selvam-06/pos-admin-panel" -ForegroundColor Blue
    } else {
        Write-Host "`n❌ Push failed. Check your GitHub credentials." -ForegroundColor Red
    }
} else {
    Write-Host "`n❌ Commit failed." -ForegroundColor Red
}
