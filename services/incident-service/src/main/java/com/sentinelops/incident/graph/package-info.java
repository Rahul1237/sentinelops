/**
 * Service dependency graph.
 *
 * <p>This package is an extraction seam. It must not depend on incident lifecycle
 * types. Edges live in PostgreSQL and traversal runs in memory. Split the package
 * into its own service only after a profile shows that graph work contends with
 * the incident API.
 */
package com.sentinelops.incident.graph;
