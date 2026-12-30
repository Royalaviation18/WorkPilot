import { describe, expect, it } from 'vitest';
import { parseSnippetSegments } from './knowledge';

describe('parseSnippetSegments', () => {
  it('splits **highlighted** terms cleanly without altering plain text', () => {
    const segments = parseSnippetSegments('Built **Spring** **Boot** services with RustFS.');

    expect(segments).toEqual([
      { text: 'Built ', highlighted: false },
      { text: 'Spring', highlighted: true },
      { text: ' ', highlighted: false },
      { text: 'Boot', highlighted: true },
      { text: ' services with RustFS.', highlighted: false },
    ]);
  });

  it('highlights fallback query tokens when no ** markers are present', () => {
    expect(parseSnippetSegments('')).toEqual([]);
    expect(parseSnippetSegments('Plain text passage.')).toEqual([
      { text: 'Plain text passage.', highlighted: false },
    ]);
    expect(parseSnippetSegments('Backend Spring Boot developer', 'spring')).toEqual([
      { text: 'Backend ', highlighted: false },
      { text: 'Spring', highlighted: true },
      { text: ' Boot developer', highlighted: false },
    ]);
  });
});
