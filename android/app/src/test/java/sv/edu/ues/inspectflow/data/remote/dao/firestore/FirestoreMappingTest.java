package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.dto.QuestionDto;

/** Conversión de valores y de puntos de control entre la app y los documentos de Firestore. */
public class FirestoreMappingTest {

    @Test
    public void millisAcceptsDateAndNumbers() {
        assertEquals(Long.valueOf(1234L), FirestoreValues.millis(new Date(1234L)));
        assertEquals(Long.valueOf(99L), FirestoreValues.millis(99));
        assertEquals(Long.valueOf(99L), FirestoreValues.millis(99L));
        assertNull(FirestoreValues.millis("texto"));
        assertNull(FirestoreValues.millis(null));
    }

    @Test
    public void mapListIgnoresNonMaps() {
        Map<String, Object> a = new HashMap<>();
        a.put("id", "q1");
        List<Map<String, Object>> list = FirestoreValues.mapList(Arrays.asList(a, "x", 3));
        assertEquals(1, list.size());
        assertTrue(FirestoreValues.mapList("no-lista").isEmpty());
    }

    @Test
    public void questionDefaultsAreRequiredAndActive() {
        QuestionDto q = new QuestionDto();
        q.id = "q1";
        q.text = "  Revisar extintores  ";
        Map<String, Object> m = TemplateFirestoreDao.questionToMap(q, 4);
        assertEquals("Revisar extintores", m.get("text"));
        assertEquals(4, m.get("position"));
        assertEquals(true, m.get("required"));
        assertEquals(false, m.get("deleted"));
    }

    @Test
    public void questionRoundTrip() {
        QuestionDto q = new QuestionDto();
        q.id = "q2";
        q.text = "Salidas despejadas";
        q.position = 2;
        q.required = false;
        q.deleted = true;
        Map<String, Object> m = TemplateFirestoreDao.questionToMap(q, 9);
        // Firestore devuelve los enteros como Long
        m.put("position", 2L);
        QuestionDto back = TemplateFirestoreDao.questionFromMap(m);
        assertEquals("q2", back.id);
        assertEquals(Integer.valueOf(2), back.position);
        assertFalse(back.required);
        assertTrue(back.deleted);
    }

    @Test
    public void trimToNullAndBlank() {
        assertNull(FirestoreValues.trimToNull("   "));
        assertEquals("a", FirestoreValues.trimToNull(" a "));
        assertTrue(FirestoreValues.isBlank(null));
        assertFalse(FirestoreValues.isBlank("x"));
    }
}
