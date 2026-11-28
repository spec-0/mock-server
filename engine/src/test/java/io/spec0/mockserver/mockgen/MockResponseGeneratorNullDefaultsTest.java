package io.spec0.mockserver.mockgen;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * A spec that went through swagger's mapper carries {@code "default": null} and {@code "example":
 * null} on every schema. Those must read as "not set", not as "the value is null".
 */
class MockResponseGeneratorNullDefaultsTest {
  private static final ObjectMapper JSON = new ObjectMapper();

  private static final String SPEC =
      """
      {
        "openapi": "3.0.3",
        "info": {"title": "t", "version": "1"},
        "paths": {
          "/orders": {"get": {"operationId": "listOrders", "responses": {"200": {
            "description": "ok",
            "content": {"application/json": {"example": null,
              "schema": {"$ref": "#/components/schemas/Orders"}}}}}}}
        },
        "components": {"schemas": {
          "Order": {"type": "object", "required": ["id"], "default": null, "example": null,
            "properties": {
              "id": {"type": "string", "default": null},
              "status": {"type": "string", "enum": ["open", "shipped"], "default": null},
              "kind": {"const": null, "type": "string"}}},
          "Orders": {"type": "array", "default": null,
            "items": {"$ref": "#/components/schemas/Order"}}
        }}
      }
      """;

  @Test
  void nullDefaultsAndExamplesAreIgnored() throws Exception {
    JsonNode root = JSON.readTree(SPEC);
    Map<String, Map<String, JsonNode>> ops = new OpenApiParser().extractOperations(root);
    JsonNode body =
        JSON.valueToTree(
            new MockResponseGenerator(root).generateMockData(ops.get("listOrders").get("200")));

    assertTrue(body.isArray(), "expected an array, got " + body);
    assertFalse(body.isEmpty(), "expected at least one order, got " + body);
    JsonNode order = body.get(0);
    assertTrue(order.get("id").isTextual(), "id must be generated, got " + order);
    assertEquals("open", order.get("status").asText(), "enum still wins over a null default");
    assertTrue(order.get("kind").isTextual(), "a null const must not force null, got " + order);
  }

  @Test
  void mockingClientHandlesASwaggerSerializedSpec() throws Exception {
    JsonNode mocks = JSON.readTree(new MockingClient().generateMockFromString(SPEC));
    assertTrue(mocks.at("/listOrders/200").isArray(), "listOrders 200 was " + mocks);
  }
}
