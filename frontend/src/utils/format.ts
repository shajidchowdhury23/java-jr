export function formatDate(timestamp: number): string {
    return new Date(timestamp).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
  }
  
  export function messageOf(error: unknown): string {
    return error instanceof Error ? error.message : 'Unknown error';
  }