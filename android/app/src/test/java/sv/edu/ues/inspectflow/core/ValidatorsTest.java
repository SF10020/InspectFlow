package sv.edu.ues.inspectflow.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ValidatorsTest {

    @Test
    public void emails() {
        assertTrue(Validators.isEmail("pablo@empresa.com"));
        assertTrue(Validators.isEmail("  ana.perez@ues.edu.sv "));
        assertFalse(Validators.isEmail("pablo@"));
        assertFalse(Validators.isEmail("sin-arroba.com"));
        assertFalse(Validators.isEmail(null));
    }

    @Test
    public void passwords() {
        assertTrue(Validators.isValidPassword("12345678"));
        assertFalse(Validators.isValidPassword("1234567"));
        assertFalse(Validators.isValidPassword(null));
    }

    @Test
    public void colors() {
        assertTrue(Validators.isHexColor("#059669"));
        assertFalse(Validators.isHexColor("059669"));
        assertFalse(Validators.isHexColor("#12345"));
    }
}
