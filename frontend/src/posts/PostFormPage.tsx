import { type FormEvent, useState, useId } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { postsApi, type PostDetail, type PostStatus, type UpdatePostRequest } from '../api/posts';
import { categoriesApi } from '../api/categories';
import { tagsApi } from '../api/tags';
import { useAuth } from '../auth/useAuth';
import { useToast } from '../components/useToast';
import { SUPPORTED_LOCALES } from '../i18n';
import RichTextEditor from '../components/editor/RichTextEditor';
import MediaSelect from '../components/MediaSelect';
import SeoPanel from '../components/SeoPanel';
import SlugRedirects from '../components/SlugRedirects';
import { emptySeo, seoPayload, type SeoValue } from '../components/seoValue';
import { fieldErrorsOf } from '../api/pages';

function allowedTransitions(current: PostStatus, role: string): PostStatus[] {
  const isEditor = role === 'ADMIN' || role === 'EDITOR';
  switch (current) {
    case 'DRAFT':
      return isEditor ? ['REVIEW', 'PUBLISHED'] : ['REVIEW'];
    case 'REVIEW':
      return isEditor ? ['PUBLISHED', 'DRAFT', 'ARCHIVED'] : [];
    case 'PUBLISHED':
      return isEditor ? ['ARCHIVED', 'DRAFT'] : [];
    case 'ARCHIVED':
      return isEditor ? ['DRAFT'] : [];
    default:
      return [];
  }
}

export default function PostFormPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();

  const { data: post } = useQuery({
    queryKey: ['post', id],
    queryFn: () => postsApi.get(id!),
    enabled: !!id,
  });

  if (id && !post) {
    return <div className="p-8 text-gray-500 text-sm">{t('common.loading')}</div>;
  }
  // Formularwerte starten mit dem geladenen Post; ein anderer Post ergibt einen neuen Editor
  return <PostEditor key={id ?? 'new'} post={post} />;
}

/** @param post bestehender Post (Bearbeiten); aktualisiert sich nach Speichern/Statuswechsel */
function PostEditor({ post }: { post?: PostDetail }) {
  const id = post?.id;
  const isEdit = !!post;
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const { showToast } = useToast();
  const { t, i18n } = useTranslation();
  const fid = useId();

  const [title, setTitle] = useState(post?.title ?? '');
  const [slug, setSlug] = useState(post?.slug ?? '');
  const [excerpt, setExcerpt] = useState(post?.excerpt ?? '');
  const [content, setContent] = useState(post?.content ?? '');
  const [locale, setLocale] = useState(i18n.resolvedLanguage ?? 'de');
  const [categoryId, setCategoryId] = useState(post?.categoryId ?? '');
  const [selectedTagIds, setSelectedTagIds] = useState<string[]>(post?.tagIds ?? []);
  const [coverMediaId, setCoverMediaId] = useState(post?.coverMediaId ?? '');
  const [seo, setSeo] = useState<SeoValue>(emptySeo(post));
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Map<string, string>>(new Map());

  const { data: categories = [] } = useQuery({
    queryKey: ['categories-public'],
    queryFn: categoriesApi.listPublic,
  });

  const { data: tags = [] } = useQuery({
    queryKey: ['tags-public'],
    queryFn: tagsApi.listPublic,
  });

  const createMutation = useMutation({
    mutationFn: postsApi.create,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['posts'] });
      showToast(t('postForm.created'));
      navigate('/posts');
    },
    onError: (err) => {
      setFieldErrors(new Map(fieldErrorsOf(err).map((f) => [f.field, f.message])));
      showToast(t('postForm.createError'), 'error');
      setError(t('postForm.saveError'));
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ postId, data }: { postId: string; data: UpdatePostRequest }) =>
      postsApi.update(postId, data),
    onSuccess: (saved) => {
      // Das Backend kann den Slug eindeutig machen (z. B. „-2“): Feld angleichen
      setSlug(saved.slug);
      queryClient.setQueryData(['post', id], saved);
      queryClient.invalidateQueries({ queryKey: ['posts'] });
      queryClient.invalidateQueries({ queryKey: ['redirects', 'posts', id] });
      showToast(t('postForm.saved'));
    },
    onError: (err) => {
      setFieldErrors(new Map(fieldErrorsOf(err).map((f) => [f.field, f.message])));
      showToast(t('postForm.saveError'), 'error');
      setError(t('postForm.saveError'));
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: PostStatus }) =>
      postsApi.changeStatus(id, status),
    onSuccess: (data) => {
      queryClient.invalidateQueries({ queryKey: ['post', id] });
      queryClient.invalidateQueries({ queryKey: ['posts'] });
      showToast(t('postForm.statusChanged', { status: t(`status.${data.status}`) }));
    },
    onError: () => {
      showToast(t('postForm.statusError'), 'error');
      setError(t('postForm.statusError'));
    },
  });

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setFieldErrors(new Map());
    if (!content.trim()) {
      setError(t('postForm.contentRequired'));
      return;
    }
    const base = {
      title,
      content,
      excerpt: excerpt || undefined,
      categoryId: categoryId || undefined,
      tagIds: selectedTagIds,
      coverMediaId: coverMediaId || undefined,
      ...seoPayload(seo),
    };
    if (isEdit) {
      // Slug bleibt stabil und wird nur bei bewusster Änderung mitgeschickt
      const slugChanged = slug.trim() !== '' && slug !== post?.slug;
      updateMutation.mutate({ postId: id!, data: { ...base, slug: slugChanged ? slug : undefined } });
    } else {
      createMutation.mutate({ ...base, locale });
    }
  };

  const toggleTag = (tagId: string) => {
    setSelectedTagIds((prev) =>
      prev.includes(tagId) ? prev.filter((t) => t !== tagId) : [...prev, tagId],
    );
  };

  const transitions = post ? allowedTransitions(post.status, user?.role ?? 'AUTHOR') : [];
  const isSaving = createMutation.isPending || updateMutation.isPending;

  return (
    <div className="p-8 max-w-4xl">
      <div className="flex items-center gap-4 mb-6">
        <button
          onClick={() => navigate('/posts')}
          className="text-sm text-gray-500 hover:text-gray-700"
        >
          {t('common.back')}
        </button>
        <h1 className="text-xl font-semibold text-gray-900">
          {isEdit ? t('postForm.editTitle') : t('postForm.newTitle')}
        </h1>
        {post && (
          <span className="text-xs px-2 py-0.5 bg-indigo-50 text-indigo-700 rounded-full uppercase font-semibold">
            {post.locale}
          </span>
        )}
        {post && (
          <span className="text-xs px-2 py-0.5 bg-gray-100 text-gray-600 rounded-full">
            {t(`status.${post.status}`)}
          </span>
        )}
      </div>

      {error && (
        <div className="mb-4 p-3 bg-red-50 text-red-600 text-sm rounded-lg">{error}</div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5">
        <div>
          <label htmlFor={`${fid}-title`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldTitle')}</label>
          <input
            id={`${fid}-title`}
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
            maxLength={200}
            className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>

        {isEdit && (
          <div>
            <label htmlFor={`${fid}-slug`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldSlug')}</label>
            <input
              id={`${fid}-slug`}
              type="text"
              value={slug}
              onChange={(e) => setSlug(e.target.value)}
              maxLength={270}
              className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            <p className="text-xs text-gray-500 mt-1">{t('postForm.slugHint')}</p>
          </div>
        )}

        <div>
          <label htmlFor={`${fid}-excerpt`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldExcerpt')}</label>
          <input
            id={`${fid}-excerpt`}
            type="text"
            value={excerpt}
            onChange={(e) => setExcerpt(e.target.value)}
            maxLength={500}
            className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>

        {!isEdit && (
          <div>
            <label htmlFor={`${fid}-locale`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldLanguage')}</label>
            <select
              id={`${fid}-locale`}
              value={locale}
              onChange={(e) => setLocale(e.target.value)}
              className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            >
              {SUPPORTED_LOCALES.map((loc) => (
                <option key={loc} value={loc}>
                  {loc.toUpperCase()}
                </option>
              ))}
            </select>
          </div>
        )}

        <div className="grid grid-cols-2 gap-4">
          <div>
            <label htmlFor={`${fid}-category`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldCategory')}</label>
            <select
              id={`${fid}-category`}
              value={categoryId}
              onChange={(e) => setCategoryId(e.target.value)}
              className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            >
              <option value="">{t('postForm.noCategory')}</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <span id={`${fid}-tags`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldTags')}</span>
            <div role="group" aria-labelledby={`${fid}-tags`} className="border border-gray-300 rounded-lg px-3 py-2 flex flex-wrap gap-1.5 min-h-[38px]">
              {tags.map((tag) => (
                <button
                  key={tag.id}
                  type="button"
                  onClick={() => toggleTag(tag.id)}
                  aria-pressed={selectedTagIds.includes(tag.id)}
                  className={`text-xs px-2 py-0.5 rounded-full border transition-colors ${
                    selectedTagIds.includes(tag.id)
                      ? 'bg-blue-600 text-white border-blue-600'
                      : 'bg-white text-gray-600 border-gray-300 hover:border-blue-400'
                  }`}
                >
                  {tag.name}
                </button>
              ))}
            </div>
          </div>
        </div>

        <div role="group" aria-labelledby={`${fid}-cover`}>
          <span id={`${fid}-cover`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldCoverImage')}</span>
          <p className="text-xs text-gray-500 mb-2">{t('postForm.coverHint')}</p>
          <MediaSelect
            wide
            value={coverMediaId ? [coverMediaId] : []}
            onChange={(ids) => setCoverMediaId(ids[0] ?? '')}
            dialogTitle={t('postForm.fieldCoverImage')}
          />
        </div>

        <div>
          <span id={`${fid}-content`} className="block text-sm font-medium text-gray-700 mb-1">{t('postForm.fieldContent')}</span>
          <RichTextEditor value={content} onChange={setContent} labelledBy={`${fid}-content`} />
        </div>

        <SeoPanel
          value={seo}
          onChange={(patch) => setSeo((s) => ({ ...s, ...patch }))}
          locale={post?.locale ?? locale}
          route={{ key: 'post', slug }}
          fallbackTitle={title}
          fallbackDescription={excerpt}
          fallbackImageId={coverMediaId || undefined}
          errors={fieldErrors}
        />

        {isEdit && <SlugRedirects kind="posts" id={id!} routeKey="post" />}

        <div className="flex items-center gap-3 pt-2">
          <button
            type="submit"
            disabled={isSaving}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-5 py-2 rounded-lg transition-colors"
          >
            {isSaving ? t('common.saving') : t('common.save')}
          </button>

          {isEdit && post && (
            <select
              aria-label={t('postForm.changeStatus')}
              value=""
              disabled={statusMutation.isPending || transitions.length === 0}
              onChange={(e) => {
                const status = e.target.value as PostStatus;
                if (status) statusMutation.mutate({ id: id!, status });
              }}
              className="text-sm border border-gray-300 rounded-lg px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:opacity-50 disabled:cursor-not-allowed"
            >
              <option value="">
                {statusMutation.isPending
                  ? t('postForm.statusChanging')
                  : t('postForm.statusPlaceholder', { status: t(`status.${post.status}`) })}
              </option>
              {transitions.map((s) => (
                <option key={s} value={s}>
                  → {t(`status.${s}`)}
                </option>
              ))}
            </select>
          )}

          <button
            type="button"
            onClick={() => navigate('/posts')}
            className="text-sm text-gray-500 hover:text-gray-700 px-3 py-2"
          >
            {t('common.cancel')}
          </button>
        </div>
      </form>
    </div>
  );
}
