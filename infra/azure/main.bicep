// FlowStream - Azure baseline (blueprint). Revisar SKUs/rede/segurança para produção.
@description('Localização dos recursos')
param location string = resourceGroup().location

@description('Prefixo curto para nomes (ex: flws-dev)')
param namePrefix string

@description('Senha do PostgreSQL (fornecer via parâmetro seguro no deploy real)')
@secure()
param postgresAdminPassword string

@description('OIDC issuer (Entra ID) - opcional para referência')
param jwtIssuerUri string = ''

var acrName = replace('${namePrefix}acr', '-', '')
var aksName = '${namePrefix}-aks'
var logName = '${namePrefix}-log'
var kvName = '${namePrefix}-kv'
var pgName = '${namePrefix}-pg'
var redisName = '${namePrefix}-redis'

resource log 'Microsoft.OperationalInsights/workspaces@2023-09-01' = {
  name: logName
  location: location
  properties: {
    sku: { name: 'PerGB2018' }
    retentionInDays: 30
  }
}

resource acr 'Microsoft.ContainerRegistry/registries@2023-07-01' = {
  name: acrName
  location: location
  sku: { name: 'Basic' }
  properties: { adminUserEnabled: false }
}

resource kv 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: kvName
  location: location
  properties: {
    tenantId: subscription().tenantId
    enableRbacAuthorization: true
    sku: { family: 'A', name: 'standard' }
    softDeleteRetentionInDays: 7
    publicNetworkAccess: 'Enabled' // prod: private endpoint
  }
}

resource pg 'Microsoft.DBforPostgreSQL/flexibleServers@2024-08-01' = {
  name: pgName
  location: location
  sku: { name: 'Standard_B1ms', tier: 'Burstable' }
  properties: {
    version: '17'
    administratorLogin: 'flowstream'
    administratorLoginPassword: postgresAdminPassword
    storage: { storageSizeGB: 32 }
    backup: { backupRetentionDays: 7, geoRedundantBackup: 'Disabled' }
    highAvailability: { mode: 'Disabled' }
  }
}

resource pgDb 'Microsoft.DBforPostgreSQL/flexibleServers/databases@2024-08-01' = {
  parent: pg
  name: 'flowstream'
}

resource redis 'Microsoft.Cache/redis@2023-08-01' = {
  name: redisName
  location: location
  properties: {
    sku: { name: 'Basic', family: 'C', capacity: 0 }
    enableNonSslPort: false
    minimumTlsVersion: '1.2'
  }
}

resource aks 'Microsoft.ContainerService/managedClusters@2024-09-01' = {
  name: aksName
  location: location
  identity: { type: 'SystemAssigned' }
  properties: {
    dnsPrefix: '${namePrefix}-dns'
    agentPoolProfiles: [
      {
        name: 'system'
        count: 1
        vmSize: 'Standard_B4ms'
        mode: 'System'
        osType: 'Linux'
        type: 'VirtualMachineScaleSets'
      }
    ]
    addonProfiles: {
      omsagent: {
        enabled: true
        config: { logAnalyticsWorkspaceResourceID: log.id }
      }
    }
  }
}

// Permite AKS puxar imagens do ACR
resource acrPull 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(acr.id, aks.id, 'acrpull')
  scope: acr
  properties: {
    principalId: aks.properties.identityProfile.kubeletidentity.objectId
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', '7f951dda-4ed3-4680-a7ca-43fe172d538d')
  }
}

output acrLoginServer string = acr.properties.loginServer
output aksNameOut string = aks.name
output postgresHost string = pg.properties.fullyQualifiedDomainName
output redisHost string = redis.properties.hostName
output keyVaultUri string = kv.properties.vaultUri
output jwtIssuerUriOut string = jwtIssuerUri