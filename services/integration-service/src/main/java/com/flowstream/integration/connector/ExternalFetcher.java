package com.flowstream.integration.connector;

import java.util.List;
import java.util.Map;

public interface ExternalFetcher {

    List<Map<String, Object>> fetch(String endpointUrl);
}
