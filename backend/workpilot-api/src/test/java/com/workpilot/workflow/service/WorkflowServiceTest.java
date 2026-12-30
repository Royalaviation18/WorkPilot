package com.workpilot.workflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.identity.service.UserDirectory;
import com.workpilot.identity.service.UserSummary;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.service.KnowledgeQueryService;
import com.workpilot.workflow.api.dto.CreateWorkflowRequest;
import com.workpilot.workflow.api.dto.CreateWorkflowRequest.StepRequest;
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
import com.workpilot.workspace.domain.Workspace;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class WorkflowServiceTest {

    @Mock
    private WorkspaceAccessService workspaceAccessService;
    @Mock
    private WorkflowDefinitionRepository definitionRepository;
    @Mock
    private WorkflowDefinitionStepRepository definitionStepRepository;
    @Mock
    private WorkflowRunRepository runRepository;
    @Mock
    private WorkflowRunStepRepository runStepRepository;
    @Mock
    private WorkflowAuditLogRepository auditLogRepository;
    @Mock
    private DocumentRepository documentRepository;
    @Mock
    private KnowledgeQueryService knowledgeQueryService;
    @Mock
    private UserDirectory userDirectory;

    private WorkflowService workflowService;

    @BeforeEach
    void setUp() {
        workflowService = new WorkflowService(
                workspaceAccessService,
                definitionRepository,
                definitionStepRepository,
                runRepository,
                runStepRepository,
                auditLogRepository,
                documentRepository,
                knowledgeQueryService,
                userDirectory
        );
    }

    @Test
    void createDefinitionPersistsOrderedStepsAndRejectsViewerApproval() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        CreateWorkflowRequest invalidReq = new CreateWorkflowRequest(
                "Spec Review",
                "Check and approve",
                List.of(new StepRequest("Sign off", WorkflowStepType.APPROVAL, WorkspaceRole.VIEWER, null))
        );

        assertThatThrownBy(() -> workflowService.createDefinition(workspaceId, userId, invalidReq))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("at least MEMBER role");

        CreateWorkflowRequest validReq = new CreateWorkflowRequest(
                "Spec Review",
                "Automated search + admin sign off",
                List.of(
                        new StepRequest("Search context", WorkflowStepType.KNOWLEDGE_SEARCH, null, "Spring Boot"),
                        new StepRequest("Lead approval", WorkflowStepType.APPROVAL, WorkspaceRole.ADMIN, "Confirm readiness")
                )
        );

        when(definitionRepository.existsByWorkspaceIdAndNameIgnoreCase(workspaceId, "Spec Review")).thenReturn(false);
        when(definitionRepository.save(any(WorkflowDefinition.class))).thenAnswer(inv -> {
            WorkflowDefinition def = inv.getArgument(0);
            ReflectionTestUtils.setField(def, "id", UUID.randomUUID());
            return def;
        });
        when(definitionStepRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkflowDefinitionResponse response = workflowService.createDefinition(workspaceId, userId, validReq);

        assertThat(response.name()).isEqualTo("Spec Review");
        assertThat(response.steps()).hasSize(2);
        assertThat(response.steps().get(0).stepOrder()).isEqualTo(1);
        assertThat(response.steps().get(1).requiredRole()).isEqualTo(WorkspaceRole.ADMIN);
    }

    @Test
    void startRunExecutesKnowledgeStepAndPausesAtApprovalGate() {
        UUID workspaceId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        WorkflowDefinition def = new WorkflowDefinition(workspaceId, "Doc Review", null, userId);
        ReflectionTestUtils.setField(def, "id", workflowId);

        WorkflowDefinitionStep step1 = new WorkflowDefinitionStep(
                workflowId, 1, "Retrieve summary", WorkflowStepType.KNOWLEDGE_SEARCH, WorkspaceRole.MEMBER, "architecture"
        );
        WorkflowDefinitionStep step2 = new WorkflowDefinitionStep(
                workflowId, 2, "Admin approval", WorkflowStepType.APPROVAL, WorkspaceRole.ADMIN, "Sign off"
        );

        when(definitionRepository.findByIdAndWorkspaceId(workflowId, workspaceId)).thenReturn(Optional.of(def));
        when(definitionStepRepository.findAllByWorkflowIdOrderByStepOrderAsc(workflowId))
                .thenReturn(List.of(step1, step2));
        when(runRepository.save(any(WorkflowRun.class))).thenAnswer(inv -> {
            WorkflowRun r = inv.getArgument(0);
            if (r.getId() == null) {
                ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            }
            return r;
        });
        when(runStepRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(auditLogRepository.save(any(WorkflowAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(knowledgeQueryService.ask(workspaceId, userId, "architecture", 4)).thenReturn(
                new KnowledgeAskResponse("architecture", "Modular monolith overview.", false, "none", "FULL_TEXT", List.of())
        );
        when(userDirectory.findAllByIds(any())).thenReturn(
                Map.of(userId, new UserSummary(userId, "rohit@example.com", "Rohit", true))
        );

        WorkflowRunResponse result = workflowService.startRun(
                workspaceId, workflowId, userId, new StartWorkflowRunRequest(null, null)
        );

        assertThat(result.status()).isEqualTo(WorkflowRunStatus.WAITING_APPROVAL);
        assertThat(result.currentStepOrder()).isEqualTo(2);
        assertThat(result.steps().get(0).status()).isEqualTo(WorkflowStepStatus.COMPLETED);
        assertThat(result.steps().get(0).outputSummary()).contains("Modular monolith overview.");
        assertThat(result.steps().get(1).status()).isEqualTo(WorkflowStepStatus.WAITING_APPROVAL);
        assertThat(result.auditLogs()).extracting(WorkflowRunResponse.AuditLogResponse::action)
                .containsExactly("RUN_STARTED", "STEP_COMPLETED", "APPROVAL_REQUESTED");
    }

    @Test
    void decideStepApproveAdvancesRemainingStepsToCompleted() {
        UUID workspaceId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        UUID requesterId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        WorkflowRun run = new WorkflowRun(workspaceId, workflowId, "Doc Review", requesterId, null, null);
        ReflectionTestUtils.setField(run, "id", runId);
        run.awaitApproval(1);

        WorkflowRunStep approvalStep = new WorkflowRunStep(
                runId,
                new WorkflowDefinitionStep(workflowId, 1, "Approve", WorkflowStepType.APPROVAL, WorkspaceRole.ADMIN, null)
        );
        approvalStep.markWaitingApproval();

        WorkflowRunStep finalStep = new WorkflowRunStep(
                runId,
                new WorkflowDefinitionStep(workflowId, 2, "Finalize", WorkflowStepType.ACTION_LOG, WorkspaceRole.MEMBER, "Done")
        );

        when(runRepository.findByIdAndWorkspaceId(runId, workspaceId)).thenReturn(Optional.of(run));
        when(runStepRepository.findAllByRunIdOrderByStepOrderAsc(runId)).thenReturn(List.of(approvalStep, finalStep));
        when(auditLogRepository.findAllByRunIdOrderByCreatedAtAsc(runId)).thenReturn(List.of());
        when(auditLogRepository.save(any(WorkflowAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any(WorkflowRun.class))).thenAnswer(inv -> inv.getArgument(0));
        when(runStepRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userDirectory.findAllByIds(any())).thenReturn(Map.of());

        WorkflowRunResponse result = workflowService.decideStep(
                workspaceId,
                runId,
                1,
                adminId,
                new StepDecisionRequest(ApprovalDecision.APPROVE, "Looks solid")
        );

        verify(workspaceAccessService).requireAccess(workspaceId, adminId, WorkspaceRole.ADMIN);
        assertThat(result.status()).isEqualTo(WorkflowRunStatus.COMPLETED);
        assertThat(result.steps().get(0).status()).isEqualTo(WorkflowStepStatus.COMPLETED);
        assertThat(result.steps().get(1).status()).isEqualTo(WorkflowStepStatus.COMPLETED);
        assertThat(result.auditLogs()).extracting(WorkflowRunResponse.AuditLogResponse::action)
                .containsExactly("STEP_APPROVED", "STEP_COMPLETED", "RUN_COMPLETED");
    }

    @Test
    void decideStepRejectSkipsRemainingStepsAndMarksRunRejected() {
        UUID workspaceId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        WorkflowRun run = new WorkflowRun(workspaceId, workflowId, "Doc Review", UUID.randomUUID(), null, null);
        ReflectionTestUtils.setField(run, "id", runId);
        run.awaitApproval(1);

        WorkflowRunStep approvalStep = new WorkflowRunStep(
                runId,
                new WorkflowDefinitionStep(workflowId, 1, "Approve", WorkflowStepType.APPROVAL, WorkspaceRole.ADMIN, null)
        );
        approvalStep.markWaitingApproval();

        WorkflowRunStep skippedStep = new WorkflowRunStep(
                runId,
                new WorkflowDefinitionStep(workflowId, 2, "Finalize", WorkflowStepType.ACTION_LOG, WorkspaceRole.MEMBER, null)
        );

        when(runRepository.findByIdAndWorkspaceId(runId, workspaceId)).thenReturn(Optional.of(run));
        when(runStepRepository.findAllByRunIdOrderByStepOrderAsc(runId)).thenReturn(List.of(approvalStep, skippedStep));
        when(auditLogRepository.findAllByRunIdOrderByCreatedAtAsc(runId)).thenReturn(List.of());
        when(auditLogRepository.save(any(WorkflowAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(runRepository.save(any(WorkflowRun.class))).thenAnswer(inv -> inv.getArgument(0));
        when(runStepRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userDirectory.findAllByIds(any())).thenReturn(Map.of());

        WorkflowRunResponse result = workflowService.decideStep(
                workspaceId,
                runId,
                1,
                adminId,
                new StepDecisionRequest(ApprovalDecision.REJECT, "Missing diagrams")
        );

        assertThat(result.status()).isEqualTo(WorkflowRunStatus.REJECTED);
        assertThat(result.steps().get(0).status()).isEqualTo(WorkflowStepStatus.REJECTED);
        assertThat(result.steps().get(1).status()).isEqualTo(WorkflowStepStatus.SKIPPED);
    }

    @Test
    void cancelRunRejectsNonInitiatorMember() {
        UUID workspaceId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        UUID initiatorId = UUID.randomUUID();
        UUID otherMemberId = UUID.randomUUID();

        WorkflowRun run = new WorkflowRun(workspaceId, UUID.randomUUID(), "Review", initiatorId, null, null);
        ReflectionTestUtils.setField(run, "id", runId);
        run.awaitApproval(1);

        when(workspaceAccessService.requireAccess(workspaceId, otherMemberId, WorkspaceRole.MEMBER))
                .thenReturn(new WorkspaceMember(new Workspace("Eng", "eng", initiatorId), otherMemberId, WorkspaceRole.MEMBER));
        when(runRepository.findByIdAndWorkspaceId(runId, workspaceId)).thenReturn(Optional.of(run));

        assertThatThrownBy(() -> workflowService.cancelRun(workspaceId, runId, otherMemberId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }
}
