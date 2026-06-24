package org.example.mscai.aspect;

import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.mscai.annotation.Log;
import org.example.mscai.entity.OperationLog;
import org.example.mscai.repository.OperationLogRepository;
import org.example.mscai.security.SecurityUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

@Aspect
@Component
public class LogAspect {

    private final OperationLogRepository logRepository;

    public LogAspect(OperationLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @Around("@annotation(org.example.mscai.annotation.Log)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            try {
                saveLog(joinPoint, error, System.currentTimeMillis() - start);
            } catch (Exception e) {
                // 日志写库失败不能影响业务
                System.err.println("[LogAspect] 写日志失败: " + e.getMessage());
            }
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, Throwable error, long costMs) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Log anno = method.getAnnotation(Log.class);
        if (anno == null) {
            return;
        }

        OperationLog log = new OperationLog();
        log.setUsername(currentUsername());
        log.setAction(anno.action());
        log.setDescription(anno.description());
        log.setMethod(joinPoint.getTarget().getClass().getSimpleName() + "." + method.getName());
        log.setIp(currentRequestIp());
        log.setStatus(error == null ? 1 : 0);
        if (error != null) {
            log.setErrorMessage(error.getClass().getSimpleName() + ": " + error.getMessage());
        }

        logRepository.save(log);
    }

    private String currentUsername() {
        String u = SecurityUtils.currentUsername();
        return u == null ? "anonymous" : u;
    }

    private String currentRequestIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest req = attrs.getRequest();
            String ip = req.getHeader("X-Forwarded-For");
            if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
                ip = req.getHeader("X-Real-IP");
            }
            if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
                ip = req.getRemoteAddr();
            }
            return ip;
        } catch (Exception e) {
            return null;
        }
    }
}
