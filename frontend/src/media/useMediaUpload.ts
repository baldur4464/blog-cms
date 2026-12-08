import { useCallback, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { mediaApi, type MediaResponse } from '../api/media';

export interface UploadItem {
  key: string;
  name: string;
  progress: number;
  status: 'uploading' | 'done' | 'error';
}

/**
 * Mehrfach-Upload als einzelne Requests mit Fortschritt je Datei (ADR-021 Kapitel 6).
 * Fertige Uploads verschwinden aus der Liste, fehlgeschlagene bleiben bis zum Schließen sichtbar.
 */
export function useMediaUpload(onUploaded?: (media: MediaResponse) => void) {
  const queryClient = useQueryClient();
  const [items, setItems] = useState<UploadItem[]>([]);

  const patch = (key: string, changes: Partial<UploadItem>) =>
    setItems((list) => list.map((i) => (i.key === key ? { ...i, ...changes } : i)));

  const upload = useCallback(
    (files: FileList | File[]) => {
      Array.from(files).forEach((file) => {
        const key = `${file.name}-${crypto.randomUUID()}`;
        setItems((list) => [...list, { key, name: file.name, progress: 0, status: 'uploading' }]);
        mediaApi
          .upload(file, (progress) => patch(key, { progress }))
          .then((media) => {
            setItems((list) => list.filter((i) => i.key !== key));
            queryClient.invalidateQueries({ queryKey: ['media'] });
            onUploaded?.(media);
          })
          .catch(() => patch(key, { status: 'error' }));
      });
    },
    [queryClient, onUploaded],
  );

  const dismiss = (key: string) => setItems((list) => list.filter((i) => i.key !== key));

  return { items, upload, dismiss, busy: items.some((i) => i.status === 'uploading') };
}
