package com.mentormarketplace.questionbank;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.media.MediaStorage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.multipdf.PageExtractor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.stereotype.Component;

/** Opens PDFs from disk rather than memory, because the server is small and books are large. */
@Component
public class PdfPages {

    private final MediaStorage storage;

    public PdfPages(MediaStorage storage) {
        this.storage = storage;
    }

    public int count(Path pdf) {
        try (PDDocument document = open(pdf)) {
            if (document.getNumberOfPages() == 0) {
                throw new BadRequestException("This PDF has no pages");
            }
            return document.getNumberOfPages();
        } catch (InvalidPasswordException e) {
            throw new BadRequestException("This PDF is locked with a password. Remove the password and try again");
        } catch (IOException e) {
            throw new BadRequestException("This file is not a PDF we can open");
        }
    }

    /** A smaller PDF with only the given pages, counted from 1. */
    public byte[] slice(String storageKey, int first, int last) {
        try {
            Path copy = Files.createTempFile("pages-", ".pdf");
            try {
                try (InputStream in = storage.open(storageKey)) {
                    Files.copy(in, copy, StandardCopyOption.REPLACE_EXISTING);
                }
                try (PDDocument document = open(copy);
                        PDDocument part = new PageExtractor(document, first, last).extract()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    part.save(out);
                    return out.toByteArray();
                }
            } finally {
                Files.deleteIfExists(copy);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static PDDocument open(Path pdf) throws IOException {
        return Loader.loadPDF(pdf.toFile(), IOUtils.createTempFileOnlyStreamCache());
    }
}
