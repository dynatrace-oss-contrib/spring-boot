/*
 * Copyright 2012-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.boot.opentelemetry.autoconfigure;

import java.util.function.BiConsumer;

/**
 * Interface that can be implemented by beans wishing to detect OpenTelemetry resource
 * attributes from the runtime environment (for example host, operating system, process,
 * container or cloud provider details).
 * <p>
 * This is the Spring-native equivalent of an OpenTelemetry
 * <a href= "https://opentelemetry.io/docs/specs/otel/resource/sdk/">resource
 * detector</a>. Detected attributes have the lowest precedence: they are overridden by
 * the {@code OTEL_RESOURCE_ATTRIBUTES} and {@code OTEL_SERVICE_NAME} environment
 * variables and by user-defined {@code management.opentelemetry.resource-attributes}
 * properties.
 * <p>
 * Detectors are opt-in: a detector contributes attributes only when its {@link #getName()
 * name} is listed in the {@code management.opentelemetry.resource-detectors} property.
 * The order of that list also defines the order in which detectors are applied (a later
 * detector overrides an earlier one when they detect the same attribute).
 *
 * @author Joao Grassi
 * @since 4.1.0
 */
public interface OpenTelemetryResourceDetector {

	/**
	 * Return the name used to select this detector through the
	 * {@code management.opentelemetry.resource-detectors} property. Names should be
	 * unique across all registered detectors.
	 * @return the detector name
	 */
	String getName();

	/**
	 * Detect resource attributes by passing key-value pairs to the given consumer.
	 * @param attributes the consumer to which detected attributes should be applied
	 */
	void detect(BiConsumer<String, String> attributes);

}
