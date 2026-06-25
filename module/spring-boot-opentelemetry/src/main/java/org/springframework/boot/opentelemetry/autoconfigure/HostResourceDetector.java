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

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * {@link OpenTelemetryResourceDetector} that detects basic host, process and operating
 * system attributes from the runtime environment, following the OpenTelemetry
 * <a href= "https://opentelemetry.io/docs/specs/semconv/resource/">resource semantic
 * conventions</a>.
 * <p>
 * This is a demonstrative built-in detector showing how attributes detected at runtime
 * are merged into the OpenTelemetry resource.
 *
 * @author Joao Grassi
 */
class HostResourceDetector implements OpenTelemetryResourceDetector {

	@Override
	public String getName() {
		return "host";
	}

	@Override
	public void detect(BiConsumer<String, String> attributes) {
		hostName().ifPresent((hostName) -> attributes.accept("host.name", hostName));
		attributes.accept("os.type", osType());
		attributes.accept("process.pid", Long.toString(ProcessHandle.current().pid()));
	}

	private Optional<String> hostName() {
		try {
			return Optional.of(InetAddress.getLocalHost().getHostName());
		}
		catch (UnknownHostException ex) {
			return Optional.empty();
		}
	}

	private String osType() {
		String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (name.contains("windows")) {
			return "windows";
		}
		if (name.contains("mac")) {
			return "darwin";
		}
		if (name.contains("linux")) {
			return "linux";
		}
		return name;
	}

}
