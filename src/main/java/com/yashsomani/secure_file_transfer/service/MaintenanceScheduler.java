package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.repository.VerificationTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class MaintenanceScheduler {

    private static final Logger logger = LoggerFactory.getLogger(MaintenanceScheduler.class);

    private final FileShareService fileShareService;
    private final ChunkUploadService chunkUploadService;
    private final SecurityLogService securityLogService;
    private final VerificationTokenRepository verificationTokenRepository;
    private final int logRetentionDays;

    public MaintenanceScheduler(
            FileShareService fileShareService,
            ChunkUploadService chunkUploadService,
            SecurityLogService securityLogService,
            VerificationTokenRepository verificationTokenRepository,
            @Value("${app.security.log-retention-days:90}") int logRetentionDays) {
        this.fileShareService = fileShareService;
        this.chunkUploadService = chunkUploadService;
        this.securityLogService = securityLogService;
        this.verificationTokenRepository = verificationTokenRepository;
        this.logRetentionDays = logRetentionDays;
    }

    @Scheduled(fixedDelay = 60_000L)
    public void processExpiredShares() {
        try {
            int notified = fileShareService.processExpiredShares();
            if (notified > 0) {
                logger.info("Processed {} newly expired share(s)", notified);
            }
        } catch (Exception e) {
            logger.warn("Expired share processing skipped: {}", e.getMessage());
        }
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void cleanupAbandonedChunksAndTokens() {
        long cleanedChunks = chunkUploadService.cleanupAbandonedSessions();
        long cleanedTokens = verificationTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now());
        if (cleanedChunks > 0 || cleanedTokens > 0) {
            logger.info("Cleaned {} chunk session(s) and {} expired token(s)", cleanedChunks, cleanedTokens);
        }
    }

    @Scheduled(cron = "0 30 2 * * *")
    public void pruneOldSecurityLogs() {
        long purged = securityLogService.purgeLogsOlderThanDays(logRetentionDays);
        if (purged > 0) {
            logger.info("Purged {} security log(s) older than {} days", purged, logRetentionDays);
        }
    }
}
