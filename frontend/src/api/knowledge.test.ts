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

  it('returns empty array for empty input and handles plain text without markers', () => {
    expect(parseSnippetSegments('')).toEqual([]);
    expect(parseSnippetSegments('Plain text passage.')).toEqual([
      { text: 'Plain text passage.', highlighted: false },
    ]);
  });
});
