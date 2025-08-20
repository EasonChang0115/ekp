package com.example.ekp.dto;

import java.util.List;

public record ChatHistoryResponse(
    String sessionId,
    List<ChatMessage> messages) {
  public record ChatMessage(
      String role, // "user", "assistant", "system"
      String content) {
  }
}
