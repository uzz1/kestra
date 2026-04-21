package io.kestra.plugin.core.trigger;

import io.kestra.core.models.Label;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.executions.Execution;
import io.kestra.core.models.executions.ExecutionKind;
import io.kestra.core.models.executions.ExecutionTrigger;
import io.kestra.core.models.flows.Flow;
import io.kestra.core.models.flows.State;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.triggers.AbstractTrigger;
import io.kestra.core.models.triggers.TriggerOutput;
import io.kestra.core.services.LabelService;
import io.kestra.core.utils.IdUtils;
import io.kestra.core.validations.Regex;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


@SuperBuilder(toBuilder = true)
@ToString
@EqualsAndHashCode(callSuper = false)
@Getter
@NoArgsConstructor
@Plugin
@Schema(title = "Expose a flow as an MCP tool.")
public class McpToolTrigger extends AbstractTrigger implements TriggerOutput<McpToolTrigger.Output> {
    @NotNull
    @Size(min = 1, max = 64)
    @Pattern(
        regexp = "^[a-zA-Z0-9]([a-zA-Z0-9_.-]*[a-zA-Z0-9])?$",
        message = "Tool name must contain only alphanumeric characters hyphens underscores or dots and must start and end with an alphanumeric character"
    )
    private String toolName;

    @NotNull
    private String title;

    @NotNull
    private String toolDescription;

    @Builder.Default
    private Annotations annotations = new Annotations(false, true, true, false, false);

    @NotNull
    @Builder.Default
    private String mcpServer = DEFAULT_SERVER_ID;

    public static final String DEFAULT_SERVER_ID = "default";

    public Execution evaluate(
        Flow flow,
        Map<String, Object> input,
        Map<String, Object> additionalInputs,
        List<Label> additionalLabels
    ) {
        Execution execution = Execution.builder()
            .inputs(input)
            .flowId(flow.getId())
            .state(new State())
            .id(IdUtils.create())
            .flowRevision(flow.getRevision())
            .namespace(flow.getNamespace())
            .tenantId(flow.getTenantId())
            .kind(ExecutionKind.NORMAL)
            .trigger(ExecutionTrigger.of(
                this,
                (io.kestra.core.models.tasks.Output) new McpToolTrigger.Output(additionalInputs)
            ))
            .build();
        List<Label> labels = new ArrayList<>(LabelService.labelsExcludingSystem(flow.getLabels()));
        labels.add(new Label(Label.CORRELATION_ID, execution.getId()));
        labels.addAll(additionalLabels);
        return execution.withLabels(labels);
    }

    public static class Output extends HashMap<String, Object> implements io.kestra.core.models.tasks.Output  {
        public Output(Map<String, Object> map) {
            super(map);
        }
    }


    public record Annotations(
        boolean readOnly,
        boolean openWorld,
        boolean destructive,
        boolean idempotent,
        boolean returnDirect
    ) {}
}
