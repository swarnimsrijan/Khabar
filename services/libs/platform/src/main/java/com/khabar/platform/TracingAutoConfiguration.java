package com.khabar.platform;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/**
 * Strips query strings from every observation before it becomes a span or a
 * metric. HTTP client observations record the full URL ({@code http.url}),
 * so a gateway forwarding {@code ?token=...} would otherwise put the token
 * into traces (and, through the {@code uri} tag, into metric labels).
 */
@AutoConfiguration
@ConditionalOnClass(ObservationFilter.class)
public class TracingAutoConfiguration {

	@Bean
	ObservationFilter khabarQueryStrippingObservationFilter() {
		return TracingAutoConfiguration::scrub;
	}

	static Observation.Context scrub(Observation.Context context) {
		List<KeyValue> low = new ArrayList<>();
		context.getLowCardinalityKeyValues().forEach(low::add);
		low.forEach(keyValue -> replace(context, keyValue, true));
		List<KeyValue> high = new ArrayList<>();
		context.getHighCardinalityKeyValues().forEach(high::add);
		high.forEach(keyValue -> replace(context, keyValue, false));
		return context;
	}

	private static void replace(Observation.Context context, KeyValue keyValue, boolean low) {
		String key = keyValue.getKey();
		if (Redaction.isQueryKey(key)) {
			if (low) {
				context.removeLowCardinalityKeyValue(key);
			}
			else {
				context.removeHighCardinalityKeyValue(key);
			}
			return;
		}
		String value = keyValue.getValue();
		String stripped = Redaction.stripQuery(value);
		if (!stripped.equals(value)) {
			KeyValue clean = KeyValue.of(key, stripped);
			if (low) {
				context.addLowCardinalityKeyValue(clean);
			}
			else {
				context.addHighCardinalityKeyValue(clean);
			}
		}
	}

}
