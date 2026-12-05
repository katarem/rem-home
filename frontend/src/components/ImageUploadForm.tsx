import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { useTranslation } from 'react-i18next';
import { z } from 'zod';

import { ActionFeedback } from '@/components/ActionFeedback';
import { FormField } from '@/components/FormField';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import type { ActionState } from '@/lib/actionState';

type UploadErrorKey = 'fileRequired' | 'fileTooLarge';

function uploadIssue(message: UploadErrorKey) {
  return { code: 'custom', message } as const;
}

/** Client-side checks only give early feedback: the server validates the real content type and size. */
function imageUploadSchema(maxBytes: number) {
  return z.object({
    files: z.custom<FileList | undefined>().transform((files, ctx) => {
      const file = files?.item(0) ?? null;
      if (file === null) {
        ctx.addIssue(uploadIssue('fileRequired'));
        return z.NEVER;
      }
      if (file.size > maxBytes) {
        ctx.addIssue(uploadIssue('fileTooLarge'));
        return z.NEVER;
      }
      return file;
    }),
  });
}

type ImageUploadFormProps = {
  id: string;
  label: string;
  hint: string;
  /** Value of the file input `accept` attribute. */
  accept: string;
  maxBytes: number;
  tooLargeMessage: string;
  submitLabel: string;
  successMessage: string;
  state: ActionState;
  onUpload: (file: File) => void;
};

/** Single image file picker with size validation and upload feedback. */
export function ImageUploadForm({
  id,
  label,
  hint,
  accept,
  maxBytes,
  tooLargeMessage,
  submitLabel,
  successMessage,
  state,
  onUpload,
}: ImageUploadFormProps) {
  const { t } = useTranslation();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm({ resolver: zodResolver(imageUploadSchema(maxBytes)) });

  const errorKey = errors.files?.message;
  const error =
    errorKey === 'fileTooLarge'
      ? tooLargeMessage
      : errorKey === undefined
        ? undefined
        : t('upload.fileRequired');
  const isPending = state.status === 'pending';

  return (
    <form
      noValidate
      className="grid gap-3"
      onSubmit={(event) => {
        void handleSubmit(({ files }) => {
          onUpload(files);
        })(event);
      }}
    >
      <FormField id={id} label={label} hint={hint} error={error}>
        {(control) => <Input type="file" accept={accept} {...control} {...register('files')} />}
      </FormField>
      <div>
        <Button type="submit" variant="outline" disabled={isPending}>
          {isPending ? t('upload.uploading') : submitLabel}
        </Button>
      </div>
      <ActionFeedback
        state={state}
        successMessage={successMessage}
        tooLargeMessage={tooLargeMessage}
      />
    </form>
  );
}
