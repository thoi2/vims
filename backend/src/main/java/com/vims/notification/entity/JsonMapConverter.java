package com.vims.notification.entity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Map;

@Converter(autoApply = true)
public class JsonMapConverter implements AttributeConverter<Map<String, Object>, String> {
    private static final ObjectMapper om = new ObjectMapper();

    //DB에 저장할때
    @Override
    public String convertToDatabaseColumn(Map<String, Object> attribute) {
        if (attribute == null || attribute.isEmpty()) return null;
        try { return om.writeValueAsString(attribute); } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid payload", e);
        }
    }

    //DB에서 읽어 올때
    @Override
    public Map<String, Object> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return Map.of();
        try {
            return om.readValue(dbData, Map.class);
        }
        catch (Exception e) {
            throw new IllegalStateException("Invalid payload json", e);
        }
    }
}
