package com.cheatsheet.batch.reconciliation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.*;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// ============================================================================
// 1. DOMAIN MODELS & IMMUTABLE RECORDS
// ============================================================================

record BankTransaction(
        String transactionId,
        String accountNumber,
        BigDecimal amount,
        String currency,
        String transactionType, // CREDIT or DEBIT
        Instant timestamp
) {}

record ReconciliationRecord(
        String transactionId,
        String accountNumber,
        BigDecimal netAmount,
        BigDecimal fee,
        String status, // RECONCILED or FLAGGED
        Instant processedAt
) {}

// Custom Business Validation Exception for Skip Logic
class DataValidationException extends RuntimeException {
    public DataValidationException(String message) {
        super(message);
    }
}

// ============================================================================
// 2. IN-MEMORY THREAD-SAFE DATA STORE & LEDGER (SIMULATING RDBMS)
// ============================================================================

@Service
class LedgerService {
    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);
    private final Map<String, ReconciliationRecord> ledger = new ConcurrentHashMap<>();
    private final List<BankTransaction> rawFeed = new ArrayList<>();

    public LedgerService() {
        // Seed 2,500 bank transactions for reconciliation
        for (int i = 1; i <= 2500; i++) {
            BigDecimal amt = (i == 13) ? new BigDecimal("-100.00") // Poison pill for skip testing
                    : BigDecimal.valueOf(i * 10.50);
            rawFeed.add(new BankTransaction(
                    "TX-" + (10000 + i),
                    "ACC-" + (i % 50 + 100),
                    amt,
                    "USD",
                    (i % 2 == 0) ? "CREDIT" : "DEBIT",
                    Instant.now()
            ));
        }
    }

    public List<BankTransaction> getRawFeed() {
        return rawFeed;
    }

    public void persistChunk(List<? extends ReconciliationRecord> records) {
        log.info("[LEDGER] Persisting atomic chunk of {} reconciliation records to General Ledger", records.size());
        for (ReconciliationRecord r : records) {
            ledger.put(r.transactionId(), r);
        }
    }

    public int getReconciledCount() {
        return ledger.size();
    }
}

// ============================================================================
// 3. SPRING BATCH ITEM READER, PROCESSOR & WRITER COMPONENTS
// ============================================================================

@Component
@StepScope
class TransactionItemReader implements ItemStreamReader<BankTransaction> {
    private static final Logger log = LoggerFactory.getLogger(TransactionItemReader.class);
    private final List<BankTransaction> feed;
    private final AtomicInteger index = new AtomicInteger(0);

    public TransactionItemReader(LedgerService ledgerService) {
        this.feed = ledgerService.getRawFeed();
    }

    @Override
    public BankTransaction read() {
        int currentIndex = index.getAndIncrement();
        if (currentIndex < feed.size()) {
            return feed.get(currentIndex);
        }
        return null; // EOF signal
    }

    @Override
    public void open(ExecutionContext executionContext) {
        if (executionContext.containsKey("read.index")) {
            int savedIndex = executionContext.getInt("read.index");
            index.set(savedIndex);
            log.info("[CHECKPOINT] Restored reader execution context index to {}", savedIndex);
        }
    }

    @Override
    public void update(ExecutionContext executionContext) {
        executionContext.putInt("read.index", index.get());
    }

    @Override
    public void close() {}
}

@Component
class TransactionItemProcessor implements ItemProcessor<BankTransaction, ReconciliationRecord> {
    private static final Logger log = LoggerFactory.getLogger(TransactionItemProcessor.class);

    @Override
    public ReconciliationRecord process(BankTransaction item) {
        // 1. Business Validation Guard (Triggers SkipPolicy)
        if (item.amount().compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("[VALIDATION-FAILED] Invalid negative or zero amount: tx={}", item.transactionId());
            throw new DataValidationException("Invalid transaction amount: " + item.amount());
        }

        // 2. Filter internal test accounts (Filtering pattern: returning null drops the item cleanly)
        if ("ACC-999".equals(item.accountNumber())) {
            log.info("[FILTERED] Dropping test account transaction tx={}", item.transactionId());
            return null;
        }

        // 3. Fee calculation & Net Amount reconciliation
        BigDecimal fee = item.amount().multiply(new BigDecimal("0.0015")).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal net = item.amount().subtract(fee);

        return new ReconciliationRecord(
                item.transactionId(),
                item.accountNumber(),
                net,
                fee,
                "RECONCILED",
                Instant.now()
        );
    }
}

@Component
class TransactionItemWriter implements ItemWriter<ReconciliationRecord> {
    private final LedgerService ledgerService;

    public TransactionItemWriter(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @Override
    public void write(Chunk<? extends ReconciliationRecord> chunk) {
        ledgerService.persistChunk(chunk.getItems());
    }
}

// ============================================================================
// 4. STEP EXECUTION AUDIT LISTENER
// ============================================================================

@Component
class ReconciliationAuditListener implements StepExecutionListener {
    private static final Logger log = LoggerFactory.getLogger(ReconciliationAuditListener.class);

    @Override
    public void beforeStep(StepExecution stepExecution) {
        log.info("[AUDIT] Starting step={} with JobExecutionId={}", 
                stepExecution.getStepName(), stepExecution.getJobExecutionId());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        log.info("[AUDIT] Completed step={} | ReadCount={} | WriteCount={} | CommitCount={} | SkipCount={}",
                stepExecution.getStepName(),
                stepExecution.getReadCount(),
                stepExecution.getWriteCount(),
                stepExecution.getCommitCount(),
                stepExecution.getSkipCount());
        return stepExecution.getExitStatus();
    }
}

// ============================================================================
// 5. MODERN SPRING BATCH 5.X CONFIGURATION
// ============================================================================

@Configuration
class BankReconciliationBatchConfig {

    @Bean
    public Step reconcileTransactionsStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            TransactionItemReader reader,
            TransactionItemProcessor processor,
            TransactionItemWriter writer,
            ReconciliationAuditListener auditListener) {

        return new StepBuilder("reconcileTransactionsStep", jobRepository)
                .<BankTransaction, ReconciliationRecord>chunk(1000, transactionManager)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .faultTolerant()
                // Skip non-fatal data validation exceptions up to 10 items
                .skip(DataValidationException.class)
                .skipLimit(10)
                // Retry transient database locks up to 3 attempts
                .retry(TransientDataAccessException.class)
                .retryLimit(3)
                .listener(auditListener)
                .build();
    }

    @Bean
    public Job bankReconciliationJob(JobRepository jobRepository, Step reconcileTransactionsStep) {
        return new JobBuilder("bankReconciliationJob", jobRepository)
                .start(reconcileTransactionsStep)
                .build();
    }
}

// ============================================================================
// 6. APPLICATION ENTRYPOINT & RUNNER
// ============================================================================

@SpringBootApplication
public class BankReconciliationApplication {

    private static final Logger log = LoggerFactory.getLogger(BankReconciliationApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(BankReconciliationApplication.class, args);
    }

    @Bean
    public CommandLineRunner runJob(JobLauncher jobLauncher, Job bankReconciliationJob, LedgerService ledgerService) {
        return args -> {
            log.info("============================================================================");
            log.info("STARTING SPRING BATCH 5.X BANK RECONCILIATION ENGINE");
            log.info("============================================================================");

            JobParameters params = new JobParametersBuilder()
                    .addLocalDate("reconciliationDate", LocalDate.now())
                    .addLong("runTimestamp", System.currentTimeMillis())
                    .toJobParameters();

            JobExecution execution = jobLauncher.run(bankReconciliationJob, params);

            log.info("============================================================================");
            log.info("JOB EXECUTION FINISHED: Status={}", execution.getStatus());
            log.info("Total Reconciled Ledger Entries: {}", ledgerService.getReconciledCount());
            log.info("============================================================================");
        };
    }
}
