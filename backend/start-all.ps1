$basePath = "C:\projects\FinLongevity\backend"

$services = @(
    @{
        Name = "Eureka Discovery Server"
        Folder = "eureka-discovery-server"
        Port = 8010
    },
    @{
        Name = "Config Server"
        Folder = "config-server"
        Port = 8012
    },
    @{
        Name = "Identity Service"
        Folder = "identity-service"
        Port = 8080
    },
    @{
        Name = "Customer Service"
        Folder = "customer-service"
        Port = 8081
    },
    @{
        Name = "API Gateway"
        Folder = "api-gateway"
        Port = 8082
    },
    @{
        Name = "Provider Product Service"
        Folder = "provider-product-service"
        Port = 8083
    },
    @{
        Name = "Investment Service"
        Folder = "investment-service"
        Port = 8084
    },
    @{
        Name = "Payment Service"
        Folder = "payment-service"
        Port = 8085
    },
    @{
        Name = "Insurance Service"
        Folder = "insurance-service"
        Port = 8086
        },
    @{
        Name = "Goal Service"
        Folder = "goal-service"
        Port = 8087
    },
    @{
        Name = "Financial Engine Service"
        Folder = "financial-engine-service"
        Port = 8088
    }
)

foreach ($service in $services) {

    $servicePath = Join-Path $basePath $service.Folder

    Write-Host "Starting $($service.Name)..." -ForegroundColor Cyan

    if (!(Test-Path $servicePath)) {
        Write-Host "Folder not found: $servicePath" -ForegroundColor Red
        break
    }

    Start-Process powershell.exe -ArgumentList @(
        "-NoExit",
        "-Command",
        "Set-Location '$servicePath'; mvn spring-boot:run"
    )

    Write-Host "$($service.Name) launched on port $($service.Port)" -ForegroundColor Green

    Start-Sleep -Seconds 10
}

Write-Host "All configured services have been launched!" -ForegroundColor Green
