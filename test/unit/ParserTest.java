package unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import parser.Parser;
import parser.Parser.A;
import parser.Parser.C;
import parser.Parser.L;

class ParserTest {

    @Test
    void cleanRemoveComentarioEEspacos() {
        assertEquals("", Parser.clean("// só comentário"));
        assertEquals("", Parser.clean("   \t "));
        assertEquals("D=M", Parser.clean("  D = M  // fim"));
        assertEquals("@100", Parser.clean("@100"));
    }

    @Test
    void instrucaoA() {
        assertEquals(new A("100"), Parser.parseInstruction("@100"));
        assertEquals(new A("LOOP"), Parser.parseInstruction("@LOOP"));
        assertEquals(new A("R0"), Parser.parseInstruction("@R0"));
        assertTrue(new A("100").isNumber());
        assertFalse(new A("LOOP").isNumber());
        assertFalse(new A("R1").isNumber());
        assertEquals(32767, new A("32767").decimal());
    }

    @Test
    void instrucaoC() {
        assertEquals(new C("D", "M", null), Parser.parseInstruction("D=M"));
        assertEquals(new C(null, "0", "JMP"), Parser.parseInstruction("0;JMP"));
        assertEquals(new C("D", "D+1", "JGT"), Parser.parseInstruction("D=D+1;JGT"));
        assertEquals(new C("AMD", "!A", null), Parser.parseInstruction("AMD=!A"));
        assertEquals(new C(null, "D", "JLE"), Parser.parseInstruction("D;JLE"));
        assertEquals(new C("M", "D|M", null), Parser.parseInstruction("M=D|M"));
        assertEquals(new C("AM", "M-1", null), Parser.parseInstruction(Parser.clean("  AM = M - 1  ")));
    }

    @Test
    void rotulo() {
        assertEquals(new L("LOOP"), Parser.parseInstruction("(LOOP)"));
        assertEquals(new L("END"), Parser.parseInstruction(Parser.clean("(END) // fim")));
    }

    @Test
    void parseFileIgnoraComentariosELinhasVazias(@TempDir Path dir) throws IOException {
        Path asm = Files.writeString(dir.resolve("Teste.asm"),
                "// cabeçalho\n\n@2\nD=A // carrega\n   \n(LOOP)\n0;JMP\n");
        assertEquals(List.of(new A("2"), new C("D", "A", null), new L("LOOP"), new C(null, "0", "JMP")),
                Parser.parseFile(asm));
    }
}
