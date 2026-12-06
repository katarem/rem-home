import { useTranslation } from 'react-i18next';

import { ActionFeedback } from '@/components/ActionFeedback';
import { Button } from '@/components/ui/Button';
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/Dialog';
import type { ActionState } from '@/lib/actionState';

import type { AdminApp } from './adminAppTypes';

type DeleteAppDialogProps = {
  /** App to confirm the deletion of; `null` keeps the dialog closed. */
  app: AdminApp | null;
  state: ActionState;
  onConfirm: (app: AdminApp) => void;
  onCancel: () => void;
};

/** Asks for confirmation before deleting an app, which cannot be undone. */
export function DeleteAppDialog({ app, state, onConfirm, onCancel }: DeleteAppDialogProps) {
  const { t } = useTranslation(['admin', 'common']);
  const isDeleting = state.status === 'pending';

  return (
    <Dialog
      open={app !== null}
      onOpenChange={(open) => {
        if (!open) {
          onCancel();
        }
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('apps.deleteDialog.title', { name: app?.name ?? '' })}</DialogTitle>
          <DialogDescription>{t('apps.deleteDialog.description')}</DialogDescription>
        </DialogHeader>
        <ActionFeedback state={state} successMessage={t('apps.deleteDialog.success')} />
        <DialogFooter>
          <DialogClose asChild>
            <Button variant="outline">{t('actions.cancel', { ns: 'common' })}</Button>
          </DialogClose>
          <Button
            variant="destructive"
            disabled={app === null || isDeleting}
            onClick={() => {
              if (app !== null) {
                onConfirm(app);
              }
            }}
          >
            {isDeleting ? t('apps.deleteDialog.deleting') : t('apps.deleteDialog.confirm')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
