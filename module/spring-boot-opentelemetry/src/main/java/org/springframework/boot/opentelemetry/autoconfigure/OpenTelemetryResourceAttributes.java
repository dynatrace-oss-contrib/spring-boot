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

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.core.env.Environment;
import org.springframework.core.log.LogMessage;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * {@link OpenTelemetryResourceAttributes} retrieves information from the
 * {@code OTEL_RESOURCE_ATTRIBUTES} and {@code OTEL_SERVICE_NAME} environment variables
 * and merges it with the resource attributes provided by the user. User-provided resource
 * attributes take precedence. Additionally, {@code spring.application.*} related
 * properties can be applied as defaults. Resource attributes detected by
 * {@link OpenTelemetryResourceDetector} beans can also be merged in, with the lowest
 * precedence.
 * <p>
 * <a href= "https://opentelemetry.io/docs/specs/otel/resource/sdk/">OpenTelemetry
 * Resource Specification</a>
 *
 * @author Dmytro Nosan
 * @since 4.0.0
 */
public class OpenTelemetryResourceAttributes {

	private static final Log logger = LogFactory.getLog(OpenTelemetryResourceAttributes.class);

	/**
	 * Default value for service name. Used if {@code service.name} is not set and no name
	 * can be deduced from the running application.
	 */
	private static final String DEFAULT_SERVICE_NAME = "unknown_service";

	private final Environment environment;

	private final Map<String, String> resourceAttributes;

	private final List<OpenTelemetryResourceDetector> detectors;

	private final List<String> enabledDetectors;

	private final Function<String, @Nullable String> systemEnvironment;

	/**
	 * Creates a new instance of {@link OpenTelemetryResourceAttributes}.
	 * @param environment the environment
	 * @param resourceAttributes user-provided resource attributes to be used
	 */
	public OpenTelemetryResourceAttributes(Environment environment, @Nullable Map<String, String> resourceAttributes) {
		this(environment, resourceAttributes, null, null, null);
	}

	/**
	 * Creates a new instance of {@link OpenTelemetryResourceAttributes}.
	 * @param environment the environment
	 * @param resourceAttributes user-provided resource attributes to be used
	 * @param detectors the available resource detectors
	 * @param enabledDetectors the names of the detectors to apply, in order
	 * @since 4.1.0
	 */
	public OpenTelemetryResourceAttributes(Environment environment, @Nullable Map<String, String> resourceAttributes,
			@Nullable List<OpenTelemetryResourceDetector> detectors, @Nullable List<String> enabledDetectors) {
		this(environment, resourceAttributes, detectors, enabledDetectors, null);
	}

	/**
	 * Creates a new {@link OpenTelemetryResourceAttributes} instance.
	 * @param environment the environment
	 * @param resourceAttributes user-provided resource attributes to be used
	 * @param detectors the available resource detectors
	 * @param enabledDetectors the names of the detectors to apply, in order
	 * @param systemEnvironment a function to retrieve environment variables by name
	 */
	OpenTelemetryResourceAttributes(Environment environment, @Nullable Map<String, String> resourceAttributes,
			@Nullable List<OpenTelemetryResourceDetector> detectors, @Nullable List<String> enabledDetectors,
			@Nullable Function<String, @Nullable String> systemEnvironment) {
		Assert.notNull(environment, "'environment' must not be null");
		this.environment = environment;
		this.resourceAttributes = (resourceAttributes != null) ? resourceAttributes : Collections.emptyMap();
		this.detectors = (detectors != null) ? detectors : Collections.emptyList();
		this.enabledDetectors = (enabledDetectors != null) ? enabledDetectors : Collections.emptyList();
		this.systemEnvironment = (systemEnvironment != null) ? systemEnvironment : System::getenv;
	}

	/**
	 * Applies resource attributes to the provided {@link BiConsumer} after being combined
	 * from environment variables and user-defined resource attributes.
	 * <p>
	 * If a key exists in both environment variables and user-defined resources, the value
	 * from the user-defined resource takes precedence, even if it is empty.
	 * <p>
	 * Additionally, {@code spring.application.name}, or {@code unknown_service} if it is
	 * not set, will be used as the default value for {@code service.name}, and
	 * {@code spring.application.group} will serve as the default value for
	 * {@code service.namespace}.
	 * @param consumer the consumer to apply resource attributes to
	 */
	public void applyTo(BiConsumer<String, String> consumer) {
		Assert.notNull(consumer, "'consumer' must not be null");
		Map<String, String> attributes = new LinkedHashMap<>();
		applyDetectors(attributes);
		attributes.putAll(getResourceAttributesFromEnv());
		this.resourceAttributes.forEach((name, value) -> {
			if (StringUtils.hasLength(name) && value != null) {
				attributes.put(name, value);
			}
		});
		attributes.computeIfAbsent("service.name", (key) -> getApplicationName());
		attributes.computeIfAbsent("service.namespace", (key) -> getServiceNamespace());
		attributes.forEach(consumer);
	}

	private void applyDetectors(Map<String, String> attributes) {
		if (this.enabledDetectors.isEmpty()) {
			return;
		}
		Map<String, OpenTelemetryResourceDetector> detectorsByName = new LinkedHashMap<>();
		for (OpenTelemetryResourceDetector detector : this.detectors) {
			OpenTelemetryResourceDetector previous = detectorsByName.putIfAbsent(detector.getName(), detector);
			if (previous != null) {
				logger.warn(LogMessage.format(
						"Multiple OpenTelemetry resource detectors found with name '%s'; using '%s' and ignoring '%s'",
						detector.getName(), previous.getClass().getName(), detector.getClass().getName()));
			}
		}
		BiConsumer<String, String> consumer = (name, value) -> {
			if (StringUtils.hasLength(name) && value != null) {
				attributes.put(name, value);
			}
		};
		for (String name : this.enabledDetectors) {
			OpenTelemetryResourceDetector detector = detectorsByName.get(name);
			if (detector != null) {
				detector.detect(consumer);
			}
			else {
				logger.warn(LogMessage
					.format("OpenTelemetry resource detector '%s' was configured but no matching detector was found. "
							+ "Available detectors: %s", name, detectorsByName.keySet()));
			}
		}
	}

	private String getApplicationName() {
		return this.environment.getProperty("spring.application.name", DEFAULT_SERVICE_NAME);
	}

	private @Nullable String getServiceNamespace() {
		return this.environment.getProperty("spring.application.group");
	}

	/**
	 * Parses resource attributes from the {@link System#getenv()}. This method fetches
	 * attributes defined in the {@code OTEL_RESOURCE_ATTRIBUTES} and
	 * {@code OTEL_SERVICE_NAME} environment variables and provides them as key-value
	 * pairs.
	 * <p>
	 * If {@code service.name} is also provided in {@code OTEL_RESOURCE_ATTRIBUTES}, then
	 * {@code OTEL_SERVICE_NAME} takes precedence.
	 * @return resource attributes
	 */
	private Map<String, String> getResourceAttributesFromEnv() {
		Map<String, String> attributes = new LinkedHashMap<>();
		for (String attribute : StringUtils.tokenizeToStringArray(getEnv("OTEL_RESOURCE_ATTRIBUTES"), ",")) {
			int index = attribute.indexOf('=');
			if (index > 0) {
				String key = attribute.substring(0, index);
				String value = attribute.substring(index + 1);
				attributes.put(key.trim(), StringUtils.uriDecode(value.trim(), StandardCharsets.UTF_8));
			}
		}
		String otelServiceName = getEnv("OTEL_SERVICE_NAME");
		if (otelServiceName != null) {
			attributes.put("service.name", otelServiceName);
		}
		return attributes;
	}

	private @Nullable String getEnv(String name) {
		return this.systemEnvironment.apply(name);
	}

}
