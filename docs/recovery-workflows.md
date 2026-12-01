# Recovery workflows

This is the safety contract for phase 7. Nothing in this document is executable today. It is written now so the incident and AI APIs do not grow a path that bypasses it.

## Rule

The recovery service runs an action only when all of the following are true:

1. The action id is in the registry compiled into the service.
2. The action's preconditions hold for the named target.
3. Approval is present. Low-risk actions can be approved by policy. Everything else needs a person.
4. A Redis lock for that action and target is acquired. The lock TTL is the action timeout.
5. The same execution id has not already completed. Replaying the request returns the recorded result.

A model may recommend an action id. If the id is not in the registry, the recovery service rejects the recommendation and records that rejection. It does not interpret free text as a command, a shell line, a SQL statement, or an AWS API call.

## Initial allowlist

These names are reserved. The implementations will be simulated before they call ECS.

| Action id | Risk | Approval | Verification | Compensation |
| --- | --- | --- | --- | --- |
| `restart-service-instance` | medium | human | health endpoint stays up for the verification window | leave the previous instance if the new one fails |
| `roll-back-deployment` | high | human | error rate returns under the rule threshold | redeploy the rolled-back revision only through the same action, not an ad-hoc command |
| `shed-retry-traffic` | low | policy | request rate falls and the error rate does not rise | remove the shed rule |
| `apply-rate-limit` | medium | human | limit is visible in the gateway config | remove the limit |
| `restart-kafka-consumer` | low | policy | consumer lag decreases | none beyond the restart itself |
| `apply-pool-config` | high | human | pool metrics stay under the threshold and the error rate does not rise | restore the previous pool settings |

Policy approval is allowed only for the two actions marked `policy`, and only when the incident severity and the target service match a rule stored in the recovery database. A missing rule means human approval.

## Execution record

Every attempt writes an execution row before the side effect:

- execution id
- incident id
- action id
- target service
- requester
- approval source (`human` or `policy`) and approver
- status: `requested`, `running`, `verified`, `failed`, `compensated`
- start, deadline, finish
- verification evidence
- compensation result when the action fails

The service also publishes `recovery.requested.v1` and `recovery.completed.v1`. Incident-service consumes those events and attaches them to the incident. It does not mark the incident resolved because a recovery event arrived. Resolution requires the verification step to pass and an operator, or a later explicit policy, to close it.

## Timeouts and escalation

Each action has a timeout. When the deadline passes, the execution is `failed`, compensation runs if one is defined, and on-call is escalated through `incident-events`. A failed recovery does not automatically try the next action. Chaining actions without a person is how an incident becomes an outage of our own making.

## What will be simulated first

The first executor will record the intended call and return a successful verification against a fake health signal. ECS, security groups, and task roles come after that simulator has tests for rejection, replay, timeout, and compensation. The simulator and the real executor must share the registry and the state machine so the safety checks are not rewritten beside the cloud client.
