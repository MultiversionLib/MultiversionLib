package me.phoenixra.multiversion.gradle.common.tools.recipeforms;

import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;


public class RecipeFormsFilter extends FilterReader {
    private String path;
    private String version;
    private Reader form;

    public RecipeFormsFilter(Reader in) {
        super(in);
    }

    public void setPath(String path) {
        this.path = path;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    @Override
    public int read() throws IOException {
        return form().read();
    }

    @Override
    public int read(char[] buffer, int offset, int length) throws IOException {
        return form().read(buffer, offset, length);
    }

    @Override
    public long skip(long count) throws IOException {
        return form().skip(count);
    }

    @Override
    public boolean ready() throws IOException {
        return form().ready();
    }

    @Override
    public boolean markSupported() {
        return false;
    }

    private Reader form() throws IOException {
        if (form == null) {
            StringWriter text = new StringWriter();
            in.transferTo(text);
            form = new StringReader(RecipeForms.formIn(path, text.toString(), version));
        }
        return form;
    }
}
