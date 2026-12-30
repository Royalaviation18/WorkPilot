package com.workpilot.workflow.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.domain.Document;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.identity.service.UserDirectory;
import com.workpilot.identity.service.UserSummary;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.service.KnowledgeQueryService;
import com.workpilot.workflow.api.dto.CreateWorkflowRequest;
import com.workpilot.workflow.api.dto.StartWorkflowRunRequest;
import com.workpilot.workflow.api.dto.StepDecisionRequest;
import com.workpilot.workflow.api.dto.WorkflowDefinitionResponse;
import com.workpilot.workflow.api.dto.WorkflowRunResponse;
import com.workpilot.workflow.domain.ApprovalDecision;
import com.workpilot.workflow.domain.WorkflowAuditLog;
import com.workpilot.workflow.domain.WorkflowDefinition;
import com.workpilot.workflow.domain.WorkflowDefinitionStep;
import com.workpilot.workflow.domain.WorkflowRun;
import com.workpilot.workflow.domain.WorkflowRunStatus;
import com.workpilot.workflow.domain.WorkflowRunStep;
import com.workpilot.workflow.domain.WorkflowStepStatus;
import com.workpilot.workflow.domain.WorkflowStepType;
import com.workpilot.workflow.repository.WorkflowAuditLogRepository;
import com.workpilot.workflow.repository.WorkflowDefinitionRepository;
import com.workpilot.workflow.repository.WorkflowDefinitionStepRepository;
import com.workpilot.workflow.repository.WorkflowRunRepository;
import com.workpilot.workflow.repository.WorkflowRunStepRepository;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages workspace workflow definitions, execution runs, human approval gates, and audit history.
 */
@Service
public class WorkflowService {

    private static final int MAX_OUTPUT_SUMMARY_LENGTH = 1500;

    private final WorkspaceAccessService workspaceAccessService;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowDefinitionStepRepository definitionStepRepository;
    private final WorkflowRunRepository runRepository;
    private final WorkflowRunStepRepository runStepRepository;
    private final WorkflowAuditLogRepository auditLogRepository;
    private final DocumentRepository documentRepository;
    private final KnowledgeQueryService knowledgeQueryService;
    private final UserDirectory userDirectory;

    public WorkflowService(
            WorkspaceAccessService workspaceAccessService,
            WorkflowDefinitionRepository definitionRepository,
            WorkflowDefinitionStepRepository definitionStepRepository,
            WorkflowRunRepository runRepository,
            WorkflowRunStepRepository runStepRepository,
            WorkflowAuditLogRepository auditLogRepository,
            DocumentRepository documentRepository,
            KnowledgeQueryService knowledgeQueryService,
            UserDirectory userDirectory
    ) {
        this.workspaceAccessService = workspaceAccessService;
        this.definitionRepository = definitionRepository;
        this.definitionStepRepository = definitionStepRepository;
        this.runRepository = runRepository;
        this.runStepRepository = runStepRepository;
        this.auditLogRepository = auditLogRepository;
        this.documentRepository = documentRepository;
        this.knowledgeQueryService = knowledgeQueryService;
        this.userDirectory = userDirectory;
    }

    @Transactional(readOnly = true)
    public List<WorkflowDefinitionResponse> listDefinitions(UUID workspaceId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        List<WorkflowDefinition> definitions =
                definitionRepository.findAllByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        if (definitions.isEmpty()) {
            return List.of();
        }

        List<UUID> workflowIds = definitions.stream().map(WorkflowDefinition::getId).toList();
        Map<UUID, List<WorkflowDefinitionStep>> stepsByWorkflow = definitionStepRepository
                .findAllByWorkflowIdInOrderByStepOrderAsc(workflowIds)
                .stream()
                .collect(Collectors.groupingBy(WorkflowDefinitionStep::getWorkflowId));

        return definitions.stream()
                .map(def -> WorkflowDefinitionResponse.from(
                        def,
                        stepsByWorkflow.getOrDefault(def.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public WorkflowDefinitionResponse createDefinition(
            UUID workspaceId,
            UUID userId,
            CreateWorkflowRequest request
    ) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);

        String name = request.name().trim();
        if (definitionRepository.existsByWorkspaceIdAndNameIgnoreCase(workspaceId, name)) {
            throw ApiException.conflict("A workflow named \"" + name + "\" already exists in this workspace");
        }

        String description = trimToNull(request.description());
        WorkflowDefinition definition = definitionRepository.save(
                new WorkflowDefinition(workspaceId, name, description, userId)
        );

        List<WorkflowDefinitionStep> steps = new ArrayList<>(request.steps().size());
        for (int i = 0; i < request.steps().size(); i++) {
            CreateWorkflowRequest.StepRequest stepReq = request.steps().get(i);
            WorkspaceRole requiredRole = resolveStepRole(stepReq.stepType(), stepReq.requiredRole());
            steps.add(new WorkflowDefinitionStep(
                    definition.getId(),
                    i + 1,
                    stepReq.name().trim(),
                    stepReq.stepType(),
                    requiredRole,
                    trimToNull(stepReq.configPrompt())
            ));
        }

        List<WorkflowDefinitionStep> savedSteps = definitionStepRepository.saveAll(steps);
        return WorkflowDefinitionResponse.from(definition, savedSteps);
    }

    @Transactional
    public void deleteDefinition(UUID workspaceId, UUID workflowId, UUID userId) {
        WorkspaceMember actor = workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);
        WorkflowDefinition definition = definitionRepository.findByIdAndWorkspaceId(workflowId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Workflow definition not found"));

        boolean canDelete = actor.getRole().hasAtLeast(WorkspaceRole.ADMIN)
                || definition.getCreatedBy().equals(userId);
        if (!canDelete) {
            throw ApiException.forbidden("Only workspace admins or the workflow creator can delete this workflow");
        }

        definitionRepository.delete(definition);
    }

    @Transactional
    public WorkflowRunResponse startRun(
            UUID workspaceId,
            UUID workflowId,
            UUID userId,
            StartWorkflowRunRequest request
    ) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);

        WorkflowDefinition definition = definitionRepository.findByIdAndWorkspaceId(workflowId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Workflow definition not found"));

        List<WorkflowDefinitionStep> templates =
                definitionStepRepository.findAllByWorkflowIdOrderByStepOrderAsc(workflowId);
        if (templates.isEmpty()) {
            throw ApiException.badRequest("Workflow definition has no steps to execute");
        }

        Document linkedDocument = null;
        if (request != null && request.documentId() != null) {
            linkedDocument = documentRepository.findByIdAndWorkspaceId(request.documentId(), workspaceId)
                    .orElseThrow(() -> ApiException.notFound("Linked document not found in this workspace"));
        }

        String inputText = request != null ? trimToNull(request.inputText()) : null;
        WorkflowRun run = runRepository.save(new WorkflowRun(
                workspaceId,
                definition.getId(),
                definition.getName(),
                userId,
                linkedDocument != null ? linkedDocument.getId() : null,
                inputText
        ));

        List<WorkflowRunStep> runSteps = runStepRepository.saveAll(
                templates.stream().map(t -> new WorkflowRunStep(run.getId(), t)).toList()
        );

        List<WorkflowAuditLog> auditLogs = new ArrayList<>();
        auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                workspaceId,
                run.getId(),
                null,
                userId,
                "RUN_STARTED",
                "Started workflow \"" + definition.getName() + "\""
        )));

        advanceRun(run, runSteps, auditLogs, userId, linkedDocument);
        runRepository.save(run);
        runStepRepository.saveAll(runSteps);

        return hydrateRun(run, runSteps, auditLogs);
    }

    @Transactional(readOnly = true)
    public List<WorkflowRunResponse> listRuns(UUID workspaceId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        List<WorkflowRun> runs = runRepository.findAllByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        if (runs.isEmpty()) {
            return List.of();
        }

        List<UUID> runIds = runs.stream().map(WorkflowRun::getId).toList();
        Map<UUID, List<WorkflowRunStep>> stepsByRun = runStepRepository
                .findAllByRunIdInOrderByStepOrderAsc(runIds)
                .stream()
                .collect(Collectors.groupingBy(WorkflowRunStep::getRunId));
        Map<UUID, List<WorkflowAuditLog>> logsByRun = auditLogRepository
                .findAllByRunIdInOrderByCreatedAtAsc(runIds)
                .stream()
                .collect(Collectors.groupingBy(WorkflowAuditLog::getRunId));

        Map<UUID, UserSummary> users = resolveUsers(runs, stepsByRun.values().stream().flatMap(List::stream).toList(),
                logsByRun.values().stream().flatMap(List::stream).toList());

        return runs.stream()
                .map(run -> WorkflowRunResponse.from(
                        run,
                        stepsByRun.getOrDefault(run.getId(), List.of()),
                        logsByRun.getOrDefault(run.getId(), List.of()),
                        users
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkflowRunResponse getRun(UUID workspaceId, UUID runId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        WorkflowRun run = runRepository.findByIdAndWorkspaceId(runId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Workflow run not found"));
        List<WorkflowRunStep> steps = runStepRepository.findAllByRunIdOrderByStepOrderAsc(runId);
        List<WorkflowAuditLog> auditLogs = auditLogRepository.findAllByRunIdOrderByCreatedAtAsc(runId);
        return hydrateRun(run, steps, auditLogs);
    }

    @Transactional
    public WorkflowRunResponse decideStep(
            UUID workspaceId,
            UUID runId,
            int stepOrder,
            UUID userId,
            StepDecisionRequest request
    ) {
        WorkflowRun run = runRepository.findByIdAndWorkspaceId(runId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Workflow run not found"));

        if (run.getStatus() != WorkflowRunStatus.WAITING_APPROVAL) {
            throw new ApiException(HttpStatus.CONFLICT, "Workflow run is not currently awaiting approval");
        }

        List<WorkflowRunStep> steps = runStepRepository.findAllByRunIdOrderByStepOrderAsc(runId);
        WorkflowRunStep targetStep = steps.stream()
                .filter(step -> step.getStepOrder() == stepOrder)
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Workflow step not found"));

        if (targetStep.getStatus() != WorkflowStepStatus.WAITING_APPROVAL) {
            throw new ApiException(HttpStatus.CONFLICT, "This step is not awaiting approval");
        }

        workspaceAccessService.requireAccess(workspaceId, userId, targetStep.getRequiredRole());

        String comment = trimToNull(request.comment());
        List<WorkflowAuditLog> auditLogs = new ArrayList<>(auditLogRepository.findAllByRunIdOrderByCreatedAtAsc(runId));

        if (request.decision() == ApprovalDecision.APPROVE) {
            String summary = comment != null
                    ? "Approved: " + comment
                    : "Approved by " + targetStep.getRequiredRole() + "+";
            targetStep.markCompleted(summary, userId, comment);
            auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                    workspaceId,
                    runId,
                    stepOrder,
                    userId,
                    "STEP_APPROVED",
                    "Approved step \"" + targetStep.getName() + "\"" + (comment != null ? ": " + comment : "")
            )));

            run.markRunning(stepOrder);
            Document linkedDoc = run.getDocumentId() != null
                    ? documentRepository.findByIdAndWorkspaceId(run.getDocumentId(), workspaceId).orElse(null)
                    : null;
            advanceRun(run, steps, auditLogs, userId, linkedDoc);
        } else {
            targetStep.markRejected(userId, comment);
            skipRemainingPendingSteps(steps);
            run.markRejected(stepOrder);
            auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                    workspaceId,
                    runId,
                    stepOrder,
                    userId,
                    "STEP_REJECTED",
                    "Rejected step \"" + targetStep.getName() + "\"" + (comment != null ? ": " + comment : "")
            )));
        }

        runRepository.save(run);
        runStepRepository.saveAll(steps);
        return hydrateRun(run, steps, auditLogs);
    }

    @Transactional
    public WorkflowRunResponse cancelRun(UUID workspaceId, UUID runId, UUID userId) {
        WorkspaceMember actor = workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);
        WorkflowRun run = runRepository.findByIdAndWorkspaceId(runId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Workflow run not found"));

        boolean canCancel = actor.getRole().hasAtLeast(WorkspaceRole.ADMIN)
                || run.getTriggeredBy().equals(userId);
        if (!canCancel) {
            throw ApiException.forbidden("Only workspace admins or the run initiator can cancel this run");
        }

        if (run.getStatus() == WorkflowRunStatus.COMPLETED
                || run.getStatus() == WorkflowRunStatus.REJECTED
                || run.getStatus() == WorkflowRunStatus.CANCELLED
                || run.getStatus() == WorkflowRunStatus.FAILED) {
            throw new ApiException(HttpStatus.CONFLICT, "Finished workflow runs cannot be cancelled");
        }

        List<WorkflowRunStep> steps = runStepRepository.findAllByRunIdOrderByStepOrderAsc(runId);
        for (WorkflowRunStep step : steps) {
            if (step.getStatus() == WorkflowStepStatus.PENDING
                    || step.getStatus() == WorkflowStepStatus.WAITING_APPROVAL) {
                step.markSkipped();
            }
        }
        run.markCancelled();

        List<WorkflowAuditLog> auditLogs = new ArrayList<>(auditLogRepository.findAllByRunIdOrderByCreatedAtAsc(runId));
        auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                workspaceId,
                runId,
                null,
                userId,
                "RUN_CANCELLED",
                "Run cancelled"
        )));

        runRepository.save(run);
        runStepRepository.saveAll(steps);
        return hydrateRun(run, steps, auditLogs);
    }

    private void advanceRun(
            WorkflowRun run,
            List<WorkflowRunStep> steps,
            List<WorkflowAuditLog> auditLogs,
            UUID actorId,
            Document linkedDoc
    ) {
        for (WorkflowRunStep step : steps) {
            if (step.getStatus() != WorkflowStepStatus.PENDING) {
                continue;
            }

            if (step.getStepType() == WorkflowStepType.APPROVAL) {
                step.markWaitingApproval();
                run.awaitApproval(step.getStepOrder());
                auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                        run.getWorkspaceId(),
                        run.getId(),
                        step.getStepOrder(),
                        actorId,
                        "APPROVAL_REQUESTED",
                        "Awaiting " + step.getRequiredRole() + " approval for \"" + step.getName() + "\""
                )));
                return;
            }

            try {
                String output = executeAutomatedStep(run, step, actorId, linkedDoc);
                step.markCompleted(output, actorId, null);
                auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                        run.getWorkspaceId(),
                        run.getId(),
                        step.getStepOrder(),
                        actorId,
                        "STEP_COMPLETED",
                        "Completed \"" + step.getName() + "\""
                )));
            } catch (RuntimeException ex) {
                String reason = trimOutput(ex.getMessage() != null ? ex.getMessage() : "Step execution failed");
                step.markFailed(reason);
                skipRemainingPendingSteps(steps);
                run.markFailed(step.getStepOrder());
                auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                        run.getWorkspaceId(),
                        run.getId(),
                        step.getStepOrder(),
                        actorId,
                        "STEP_FAILED",
                        "Step \"" + step.getName() + "\" failed: " + reason
                )));
                return;
            }
        }

        int lastOrder = steps.isEmpty() ? 0 : steps.get(steps.size() - 1).getStepOrder();
        run.markCompleted(lastOrder);
        auditLogs.add(auditLogRepository.save(new WorkflowAuditLog(
                run.getWorkspaceId(),
                run.getId(),
                null,
                actorId,
                "RUN_COMPLETED",
                "Workflow completed all " + steps.size() + " steps"
        )));
    }

    private String executeAutomatedStep(
            WorkflowRun run,
            WorkflowRunStep step,
            UUID actorId,
            Document linkedDoc
    ) {
        if (step.getStepType() == WorkflowStepType.KNOWLEDGE_SEARCH) {
            String query = resolveSearchQuery(run, step, linkedDoc);
            KnowledgeAskResponse response = knowledgeQueryService.ask(run.getWorkspaceId(), actorId, query, 4);
            int citationCount = response.citations() != null ? response.citations().size() : 0;
            String prefix = "Query: \"" + query + "\" (" + citationCount
                    + (citationCount == 1 ? " passage)" : " passages)") + "\n";
            return trimOutput(prefix + response.answer());
        }

        StringBuilder note = new StringBuilder();
        if (step.getConfigPrompt() != null && !step.getConfigPrompt().isBlank()) {
            note.append(step.getConfigPrompt().trim());
        } else {
            note.append("Recorded completion for \"").append(step.getName()).append("\".");
        }
        if (linkedDoc != null) {
            note.append("\nDocument: ").append(linkedDoc.getOriginalFilename());
        }
        if (run.getInputText() != null && !run.getInputText().isBlank()) {
            note.append("\nContext: ").append(run.getInputText());
        }
        return trimOutput(note.toString());
    }

    private static String resolveSearchQuery(WorkflowRun run, WorkflowRunStep step, Document linkedDoc) {
        String candidate = trimToNull(run.getInputText());
        if (candidate == null) {
            candidate = trimToNull(step.getConfigPrompt());
        }
        if (candidate == null && linkedDoc != null) {
            candidate = linkedDoc.getOriginalFilename();
        }
        if (candidate == null || candidate.length() < 2) {
            candidate = "workspace summary";
        }
        return candidate.length() > 500 ? candidate.substring(0, 500) : candidate;
    }

    private static void skipRemainingPendingSteps(List<WorkflowRunStep> steps) {
        for (WorkflowRunStep step : steps) {
            if (step.getStatus() == WorkflowStepStatus.PENDING) {
                step.markSkipped();
            }
        }
    }

    private static WorkspaceRole resolveStepRole(WorkflowStepType stepType, WorkspaceRole requestedRole) {
        if (stepType == WorkflowStepType.APPROVAL) {
            WorkspaceRole role = requestedRole != null ? requestedRole : WorkspaceRole.ADMIN;
            if (role == WorkspaceRole.VIEWER) {
                throw ApiException.badRequest("Approval steps require at least MEMBER role");
            }
            return role;
        }
        return requestedRole != null ? requestedRole : WorkspaceRole.MEMBER;
    }

    private WorkflowRunResponse hydrateRun(
            WorkflowRun run,
            List<WorkflowRunStep> steps,
            List<WorkflowAuditLog> auditLogs
    ) {
        Map<UUID, UserSummary> users = resolveUsers(List.of(run), steps, auditLogs);
        return WorkflowRunResponse.from(run, steps, auditLogs, users);
    }

    private Map<UUID, UserSummary> resolveUsers(
            List<WorkflowRun> runs,
            List<WorkflowRunStep> steps,
            List<WorkflowAuditLog> logs
    ) {
        Set<UUID> userIds = new HashSet<>();
        for (WorkflowRun run : runs) {
            if (run.getTriggeredBy() != null) {
                userIds.add(run.getTriggeredBy());
            }
        }
        for (WorkflowRunStep step : steps) {
            if (step.getActedBy() != null) {
                userIds.add(step.getActedBy());
            }
        }
        for (WorkflowAuditLog log : logs) {
            if (log.getActorId() != null) {
                userIds.add(log.getActorId());
            }
        }
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userDirectory.findAllByIds(userIds);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trimOutput(String value) {
        if (value == null || value.length() <= MAX_OUTPUT_SUMMARY_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_OUTPUT_SUMMARY_LENGTH).trim() + "…";
    }
}
