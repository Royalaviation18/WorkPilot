import { describe, expect, it } from 'vitest';
import { MAX_DOCUMENT_SIZE_BYTES, validateDocumentFile } from './documents';

function fakeFile(name: string, size: number, type = 'text/plain'): File {
  return { name, size, type } as unknown as File;
}

describe('validateDocumentFile', () => {
  it('accepts valid supported documents within size limit', () => {
    expect(validateDocumentFile(fakeFile('architecture.pdf', 1024, 'application/pdf'))).toBeNull();
    expect(validateDocumentFile(fakeFile('notes.md', 512, 'text/markdown'))).toBeNull();
  });

  it('rejects empty files, oversized files, and unsupported extensions', () => {
    expect(validateDocumentFile(fakeFile('empty.txt', 0))).toContain('empty');
    expect(validateDocumentFile(fakeFile('huge.pdf', MAX_DOCUMENT_SIZE_BYTES + 1))).toContain('25 MB');
    expect(validateDocumentFile(fakeFile('script.sh', 100))).toContain('Unsupported file type');
  });
});
