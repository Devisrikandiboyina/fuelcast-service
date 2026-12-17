package org.enggis.fuelcast.service.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.SingularAttribute;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.enggis.fuelcast.service.annotation.Auditable;
import org.enggis.fuelcast.service.context.SecurityContextUtils;
import org.enggis.fuelcast.service.entity.ApplicationLogEntity;
import org.enggis.fuelcast.service.enums.OperationType;
import org.enggis.fuelcast.service.repository.ApplicationLogRepository;
import org.hibernate.Hibernate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.temporal.TemporalAccessor;
import java.util.*;
import java.util.regex.Pattern;

@Aspect
@Component
@RequiredArgsConstructor
public class ApplicationLogAspect {

    private final ApplicationLogRepository applicationLogRepository;
    private final ObjectMapper objectMapper;
    private final EntityManagerFactory entityManagerFactory;

    private final ThreadLocal<Deque<List<AuditChange>>> auditContext = new ThreadLocal<>();

    private static final Pattern ID_PATTERN = Pattern.compile(
            "^(?i:id|ids|uuid|uuids)$|(?:Id|Ids|ID|IDs|Uuid|Uuids|UUID|UUIDs)$|(?i:[_\\-](?:id|ids|uuid|uuids))$"
    );
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
    );
    private static final Pattern NORMALIZE_PATTERN = Pattern.compile("[^a-z0-9]");
    private static final Set<String> EXCLUDED_FIELDS = Set.of(
            "createdat", "updatedat", "deletedat", "createdby", "updatedby",
            "deletedby", "version", "salt", "hash", "otp", "pin",
            "tenantid", "userid", "entityid"
    );

    private record AuditChange(UUID entityId, JsonNode previousValue, JsonNode latestValue) {}

    @Around(value = "@annotation(auditable)", argNames = "joinPoint,auditable")
    public Object captureAudit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("Audit requires a writable transaction");
        }

        String tenantId = SecurityContextUtils.getTenantId();
        UUID userId = SecurityContextUtils.getUserId();
        String userName = SecurityContextUtils.getUsername();

        if (tenantId == null || tenantId.isBlank() || userId == null) {
            throw new AccessDeniedException("Authenticated audit context is missing");
        }

        if (auditContext.get() == null) {
            auditContext.set(new ArrayDeque<>());
        }
        Deque<List<AuditChange>> stack = auditContext.get();
        stack.push(new ArrayList<>());

        try {
            Object result = joinPoint.proceed();
            List<AuditChange> changes = stack.peek();
            if (changes == null || changes.isEmpty()) {
                return result;
            }

            HttpServletRequest request = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                    ? attrs.getRequest() : null;
            String ipAddress = request != null ? request.getRemoteAddr() : null;
            String userAgent = request != null ? truncate(redactUuid(request.getHeader("User-Agent")), 512) : null;

            List<ApplicationLogEntity> logs = new ArrayList<>();
            for (AuditChange change : changes) {
                if (Objects.equals(change.previousValue(), change.latestValue())) {
                    continue;
                }
                logs.add(ApplicationLogEntity.builder()
                        .timestamp(Instant.now())
                        .tenantId(tenantId)
                        .userId(userId)
                        .userName(redactUuid(userName))
                        .module(auditable.module().name())
                        .operation(auditable.operation().name())
                        .entityType(auditable.module().name())
                        .entityId(change.entityId())
                        .message(redactUuid(buildMessage(userName, auditable)))
                        .previousValue(change.previousValue() == null ? null : change.previousValue().toString())
                        .latestValue(change.latestValue() == null ? null : change.latestValue().toString())
                        .ipAddress(ipAddress)
                        .userAgent(userAgent)
                        .build());
            }

            if (!logs.isEmpty()) {
                applicationLogRepository.saveAll(logs);
            }
            return result;
        } finally {
            stack.pop();
            if (stack.isEmpty()) {
                auditContext.remove();
            }
        }
    }

    public ObjectNode snapshot(Object entity) {
        if (entity == null) {
            return null;
        }
        ObjectNode snapshot = objectMapper.createObjectNode();
        if (!Hibernate.isInitialized(entity)) {
            return snapshot;
        }
        Object target = Hibernate.unproxy(entity);
        for (Attribute<?, ?> attribute : entityManagerFactory.getMetamodel().managedType(target.getClass()).getAttributes()) {
            String name = attribute.getName();
            if (!(attribute instanceof SingularAttribute<?, ?> singular)
                    || singular.isId()
                    || singular.isVersion()
                    || attribute.getPersistentAttributeType() != Attribute.PersistentAttributeType.BASIC
                    || isRestrictedField(name)
                    || !isScalar(attribute.getJavaType())) {
                continue;
            }
            if (Hibernate.isPropertyInitialized(target, name)) {
                putScalar(snapshot, name, readAttribute(target, attribute.getJavaMember()));
            }
        }
        return snapshot;
    }

    public void record(UUID entityId, JsonNode previousValue, JsonNode latestValue) {
        Deque<List<AuditChange>> stack = auditContext.get();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Objects.requireNonNull(entityId, "Entity ID is required");
        stack.peek().add(new AuditChange(entityId, sanitizeSnapshot(previousValue), sanitizeSnapshot(latestValue)));
    }

    private Object readAttribute(Object entity, Member member) {
        try {
            if (member instanceof Field field) {
                field.setAccessible(true);
                return field.get(entity);
            }
            if (member instanceof Method method) {
                method.setAccessible(true);
                return method.invoke(entity);
            }
            return null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private boolean isScalar(Class<?> type) {
        return type.isPrimitive()
                || type == String.class
                || type == Boolean.class
                || type == Character.class
                || Number.class.isAssignableFrom(type)
                || type.isEnum()
                || TemporalAccessor.class.isAssignableFrom(type)
                || Date.class.isAssignableFrom(type);
    }

    private void putScalar(ObjectNode snapshot, String name, Object value) {
        if (value == null) {
            snapshot.putNull(name);
        } else if (value instanceof Enum<?> enumValue) {
            snapshot.put(name, enumValue.name());
        } else if (isScalar(value.getClass())) {
            snapshot.set(name, objectMapper.valueToTree(value));
        }
    }

    private JsonNode sanitizeSnapshot(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isObject()) {
            ObjectNode result = objectMapper.createObjectNode();
            node.properties().forEach(entry -> {
                if (!isRestrictedField(entry.getKey())) {
                    result.set(entry.getKey(), sanitizeSnapshot(entry.getValue()));
                }
            });
            return result;
        }
        if (node.isArray()) {
            ArrayNode result = objectMapper.createArrayNode();
            node.forEach(item -> result.add(sanitizeSnapshot(item)));
            return result;
        }
        return node.isTextual() ? TextNode.valueOf(redactUuid(node.asText())) : node;
    }

    private boolean isRestrictedField(String field) {
        String key = NORMALIZE_PATTERN.matcher(field.toLowerCase(Locale.ROOT)).replaceAll("");
        return EXCLUDED_FIELDS.contains(key)
                || ID_PATTERN.matcher(field).find()
                || UUID_PATTERN.matcher(field).find()
                || key.contains("password")
                || key.contains("passwd")
                || key.contains("token")
                || key.contains("secret")
                || key.contains("credential")
                || key.contains("apikey")
                || key.contains("privatekey")
                || key.contains("authorization");
    }

    private String redactUuid(String value) {
        return value == null ? null : UUID_PATTERN.matcher(value).replaceAll("[REDACTED]");
    }

    private String buildMessage(String userName, Auditable auditable) {
        String action = switch (auditable.operation()) {
            case CREATE -> "created";
            case UPDATE -> "updated";
            case DELETE -> "deleted";
            case PATCH -> "modified";
            default -> "operated on";
        };
        return userName + " " + action + " " + auditable.module().name().toLowerCase(Locale.ROOT);
    }

    private String truncate(String value, int maxLength) {
        return value == null ? null : value.substring(0, Math.min(value.length(), maxLength));
    }
}

