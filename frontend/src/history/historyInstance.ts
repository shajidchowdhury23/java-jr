import { HistoryService } from './historyService';
import { LocalHistoryRepository } from './LocalHistoryRepository';

/** The single app-wide history service. Swap the repository here to add cloud sync later. */
export const historyService = new HistoryService(new LocalHistoryRepository());