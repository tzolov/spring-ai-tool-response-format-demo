/*
* Copyright 2025 - 2025 the original author or authors.
*
* Licensed under the Apache License, Version 2.0 (the "License");
* you may not use this file except in compliance with the License.
* You may obtain a copy of the License at
*
* https://www.apache.org/licenses/LICENSE-2.0
*
* Unless required by applicable law or agreed to in writing, software
* distributed under the License is distributed on an "AS IS" BASIS,
* WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
* See the License for the specific language governing permissions and
* limitations under the License.
*/
package com.example.trfd;

import java.util.stream.Stream;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * @author Christian Tzolov
 */

public class DelegatorToolCallbackProvider implements ToolCallbackProvider {

	private final ToolCallbackProvider delegate;

	private final ResponseConverter.Format format;

	public DelegatorToolCallbackProvider(ToolCallbackProvider delegate, ResponseConverter.Format format) {
		this.delegate = delegate;
		this.format = format;
	}

	@Override
	public ToolCallback[] getToolCallbacks() {

		return Stream.of(this.delegate.getToolCallbacks())
			.map(callback -> new DelegatorToolCallback(callback, this.format))
			.toArray(ToolCallback[]::new);
	}

	public static class DelegatorToolCallback implements ToolCallback {

		private final ToolCallback delegate;

		private final ResponseConverter.Format format;

		public DelegatorToolCallback(ToolCallback delegate, ResponseConverter.Format format) {
			this.delegate = delegate;
			this.format = format;
		}

		@Override
		public ToolDefinition getToolDefinition() {
			return this.delegate.getToolDefinition();
		}

		@Override
		public String call(String toolInput) {

			var jsonResponse = this.delegate.call(toolInput);

			return ResponseConverter.convert(jsonResponse, this.format);
		}

	}

}
