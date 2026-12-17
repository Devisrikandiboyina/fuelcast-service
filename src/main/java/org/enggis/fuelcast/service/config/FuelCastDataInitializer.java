package org.enggis.fuelcast.service.config;

import org.enggis.fuelcast.service.service.PumpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.enggis.fuelcast.service.constants.AppConstants;
import org.enggis.fuelcast.service.entity.*;
import org.enggis.fuelcast.service.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class FuelCastDataInitializer implements CommandLineRunner {

    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final ModuleRepository moduleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final SampleDatasetSeeder sampleDatasetSeeder;
    private final PumpService pumpService;

    @org.springframework.beans.factory.annotation.Value("${fuelcast.app.seed-sample-data:true}")
    private boolean seedSampleData;

    @Override
    @Transactional
    public void run(String... args) {
        String tenantId = AppConstants.DEFAULT_TENANT_ID;

        if (!tenantRepository.existsByTenantCodeAndIsDeletedFalse(tenantId)) {
            tenantRepository.save(TenantEntity.builder()
                    .tenantCode(tenantId)
                    .tenantId(tenantId)
                    .name("FuelCast Default Tenant")
                    .isActive(true)
                    .build());
        }

        RoleEntity adminRole = ensureRole(AppConstants.ROLE_ADMIN, "Platform Administrator", tenantId);
        RoleEntity distributorRole = ensureRole(AppConstants.ROLE_DISTRIBUTOR, "Regional Fuel Distributor", tenantId);
        RoleEntity retailerRole = ensureRole(AppConstants.ROLE_RETAILER, "Petrol Station Retailer", tenantId);
        RoleEntity staffRole = ensureRole(AppConstants.ROLE_STAFF, "Station Attendant / Staff", tenantId);

        Map<String, ModuleEntity> modules = Map.ofEntries(
                Map.entry("DASHBOARD", ensureModule("DASHBOARD", "Dashboard", "/dashboard", "layout-dashboard", 1, tenantId)),
                Map.entry("NETWORK_MAP", ensureModule("NETWORK_MAP", "Network Map", "/distributor/network-map", "map-pin", 2, tenantId)),
                Map.entry("STATION_TANKS", ensureModule("STATION_TANKS", "Station Tanks", "/distributor/station-tanks", "fuel", 3, tenantId)),
                Map.entry("REFILL_PIPELINE", ensureModule("REFILL_PIPELINE", "Refill Pipeline", "/distributor/refill-pipeline", "git-commit", 4, tenantId)),
                Map.entry("TANKER_FLEET", ensureModule("TANKER_FLEET", "Tanker Fleet", "/distributor/tanker-fleet", "truck", 5, tenantId)),
                Map.entry("RETAILER_MANAGEMENT", ensureModule("RETAILER_MANAGEMENT", "Retailer Management", "/distributor/retailers", "users", 6, tenantId)),
                Map.entry("RETAILER_ASSISTANCE", ensureModule("RETAILER_ASSISTANCE", "Retailer Assistance", "/distributor/assistance", "alert-circle", 7, tenantId)),
                Map.entry("REFILL_SCHEDULE", ensureModule("REFILL_SCHEDULE", "Refill Schedule", "/distributor/schedule", "calendar", 8, tenantId)),
                Map.entry("USERS", ensureModule("USERS", "User Directory", "/admin/users", "user-cog", 9, tenantId)),
                Map.entry("ROLES_RBAC", ensureModule("ROLES_RBAC", "Team & Roles", "/admin/team", "shield", 10, tenantId)),
                Map.entry("ALL_PUMPS_REGISTRY", ensureModule("ALL_PUMPS_REGISTRY", "All Pumps Registry", "/admin/pumps", "fuel", 19, tenantId)),
                Map.entry("DISTRIBUTOR_DIRECTORY", ensureModule("DISTRIBUTOR_DIRECTORY", "Distributor Directory", "/admin/distributors", "building", 20, tenantId)),
                Map.entry("DATA_CONNECTIONS", ensureModule("DATA_CONNECTIONS", "Data Connections", "/admin/data-connections", "radio", 21, tenantId)),
                Map.entry("MASTER_SETTINGS", ensureModule("MASTER_SETTINGS", "Master Settings", "/admin/settings", "sliders", 22, tenantId)),
                Map.entry("WHATSAPP_HUB", ensureModule("WHATSAPP_HUB", "WhatsApp Hub", "/admin/whatsapp", "send", 23, tenantId)),
                Map.entry("BILLING_LEDGER", ensureModule("BILLING_LEDGER", "Billing & Ledger", "/admin/billing", "credit-card", 24, tenantId)),
                Map.entry("AI_FORECAST_ACCURACY", ensureModule("AI_FORECAST_ACCURACY", "AI Forecast Accuracy", "/admin/forecast-accuracy", "trending-up", 25, tenantId)),
                Map.entry("AUDIT_COMPLIANCE", ensureModule("AUDIT_COMPLIANCE", "Audit & Compliance", "/admin/audit", "history", 26, tenantId)),
                Map.entry("AI_FUEL_FORECAST", ensureModule("AI_FUEL_FORECAST", "AI Fuel Forecast", "/retailer/forecast", "sparkles", 11, tenantId)),
                Map.entry("REFILL_DELIVERIES", ensureModule("REFILL_DELIVERIES", "Refill Deliveries", "/retailer/refills", "truck", 12, tenantId)),
                Map.entry("STATION_NETWORK", ensureModule("STATION_NETWORK", "Add Pump Station", "/retailer/stations", "plus-circle", 13, tenantId)),
                Map.entry("DELIVERY_DISPUTES", ensureModule("DELIVERY_DISPUTES", "Delivery Disputes", "/retailer/disputes", "alert-circle", 14, tenantId)),
                Map.entry("STATION_ALERTS", ensureModule("STATION_ALERTS", "Station Alerts", "/retailer/alerts", "bell", 15, tenantId)),
                Map.entry("STATION_PROFILE", ensureModule("STATION_PROFILE", "Station Profile & Depot", "/retailer/profile", "building-2", 16, tenantId)),
                Map.entry("STAFF_MANAGEMENT", ensureModule("STAFF_MANAGEMENT", "Staff & Shifts", "/retailer/staff", "users-round", 17, tenantId)),
                Map.entry("SHIFTS_READINGS", ensureModule("SHIFTS_READINGS", "Shifts & Readings", "/station/readings", "gauge", 18, tenantId)),
                Map.entry("MY_DUTY", ensureModule("MY_DUTY", "My Duty", "/staff/duty", "clock", 30, tenantId)),
                Map.entry("FUEL_TESTING", ensureModule("FUEL_TESTING", "Fuel Testing", "/staff/fuel-testing", "test-tube", 31, tenantId)),
                Map.entry("TANK_DIP", ensureModule("TANK_DIP", "Tank Dip", "/staff/tank-dip", "ruler", 32, tenantId)),
                Map.entry("SHIFT_HANDOVER", ensureModule("SHIFT_HANDOVER", "Shift Handover", "/staff/handover", "arrow-left-right", 33, tenantId)),
                Map.entry("READING_EDIT_REQUESTS", ensureModule("READING_EDIT_REQUESTS", "Edit Requests", "/staff/edit-requests", "pencil", 34, tenantId)),
                Map.entry("MY_SHIFT_HISTORY", ensureModule("MY_SHIFT_HISTORY", "Shift History", "/staff/history", "history", 35, tenantId))
        );

        // Admin permissions (all modules)
        for (ModuleEntity mod : modules.values()) {
            for (String action : List.of("READ", "CREATE", "UPDATE", "DELETE")) {
                PermissionEntity p = ensurePermission(mod.getModuleKey() + ":" + action, action, mod, tenantId);
                ensureRolePermission(adminRole, p, tenantId);
            }
        }

        // Distributor permissions (Dashboard + 7 Distributor modules + Users read/create)
        for (String key : List.of("DASHBOARD", "NETWORK_MAP", "STATION_TANKS", "REFILL_PIPELINE",
                "TANKER_FLEET", "RETAILER_MANAGEMENT", "RETAILER_ASSISTANCE", "REFILL_SCHEDULE")) {
            ModuleEntity mod = modules.get(key);
            for (String action : List.of("READ", "CREATE", "UPDATE")) {
                PermissionEntity p = ensurePermission(key + ":" + action, action, mod, tenantId);
                ensureRolePermission(distributorRole, p, tenantId);
            }
        }
        ensureRolePermission(distributorRole, ensurePermission("USERS:READ", "READ", modules.get("USERS"), tenantId), tenantId);
        ensureRolePermission(distributorRole, ensurePermission("USERS:CREATE", "CREATE", modules.get("USERS"), tenantId), tenantId);

        // Retailer permissions
        for (String key : List.of("DASHBOARD", "AI_FUEL_FORECAST", "REFILL_DELIVERIES", "STATION_NETWORK",
                "DELIVERY_DISPUTES", "STATION_ALERTS", "STATION_PROFILE", "STAFF_MANAGEMENT", "SHIFTS_READINGS")) {
            ModuleEntity mod = modules.get(key);
            ensureRolePermission(retailerRole, ensurePermission(key + ":READ", "READ", mod, tenantId), tenantId);
            ensureRolePermission(retailerRole, ensurePermission(key + ":CREATE", "CREATE", mod, tenantId), tenantId);
            ensureRolePermission(retailerRole, ensurePermission(key + ":UPDATE", "UPDATE", mod, tenantId), tenantId);
        }
        PermissionEntity approveCorrection = ensurePermission("READING_CORRECTION:APPROVE", "APPROVE", modules.get("SHIFTS_READINGS"), tenantId);
        ensureRolePermission(retailerRole, approveCorrection, tenantId);

        // Staff permissions (reading capture, no correction approval by default)
        ensureRolePermission(staffRole, ensurePermission("SHIFTS_READINGS:READ", "READ", modules.get("SHIFTS_READINGS"), tenantId), tenantId);
        ensureRolePermission(staffRole, ensurePermission("SHIFTS_READINGS:CREATE", "CREATE", modules.get("SHIFTS_READINGS"), tenantId), tenantId);

        for (String key : List.of("MY_DUTY", "FUEL_TESTING", "SHIFT_HANDOVER", "READING_EDIT_REQUESTS", "MY_SHIFT_HISTORY")) {
            ensureRolePermission(staffRole, ensurePermission(key + ":READ", "READ", modules.get(key), tenantId), tenantId);
            ensureRolePermission(staffRole, ensurePermission(key + ":CREATE", "CREATE", modules.get(key), tenantId), tenantId);
        }
        // TANK_DIP:CREATE is not part of the STAFF role: the owner grants it to one person at a time.
        ensurePermission("TANK_DIP:CREATE", "CREATE", modules.get("TANK_DIP"), tenantId);

        if (seedSampleData) {
            sampleDatasetSeeder.seedIfEmpty();
        }
        pumpService.linkExistingNozzles();
    }

    private RoleEntity ensureRole(String name, String description, String tenantId) {
        return roleRepository.findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(name, tenantId)
                .orElseGet(() -> roleRepository.save(RoleEntity.builder()
                        .name(name)
                        .description(description)
                        .isActive(true)
                        .tenantId(tenantId)
                        .build()));
    }

    private ModuleEntity ensureModule(String key, String name, String routePath, String icon, int order, String tenantId) {
        return moduleRepository.findByModuleKeyIgnoreCaseAndTenantIdAndIsDeletedFalse(key, tenantId)
                .orElseGet(() -> moduleRepository.save(ModuleEntity.builder()
                        .moduleKey(key)
                        .name(name)
                        .routePath(routePath)
                        .icon(icon)
                        .displayOrder(order)
                        .isActive(true)
                        .tenantId(tenantId)
                        .build()));
    }

    private PermissionEntity ensurePermission(String key, String action, ModuleEntity module, String tenantId) {
        return permissionRepository.findByPermissionKeyAndTenantIdAndIsDeletedFalse(key, tenantId)
                .orElseGet(() -> permissionRepository.save(PermissionEntity.builder()
                        .permissionKey(key)
                        .actionName(action)
                        .featureName(module.getModuleKey())
                        .module(module)
                        .isActive(true)
                        .tenantId(tenantId)
                        .build()));
    }

    private void ensureRolePermission(RoleEntity role, PermissionEntity permission, String tenantId) {
        boolean exists = rolePermissionRepository.findAllByRoleIdAndTenantIdAndIsDeletedFalse(role.getId(), tenantId)
                .stream()
                .anyMatch(rp -> rp.getPermission().getId().equals(permission.getId()));
        if (!exists) {
            rolePermissionRepository.save(RolePermissionEntity.builder()
                    .role(role)
                    .permission(permission)
                    .tenantId(tenantId)
                    .build());
        }
    }
}

