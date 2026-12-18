import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, RouterProvider } from 'react-router-dom'
import { ApiError, configure } from '@blog-cms/theme-kit'
import { LocaleGuard, NotFound, RootRedirect } from './components/Status'
import { Layout } from './layout/Layout'
import { BlogRoute, CategoryRoute, HomeRoute, PageRoute, PostRoute } from './routes/routes'
import './styles.css'

// Leer im Theme-Betrieb (gleiche Origin); gesetzt nur für eigenes Hosting (headless).
configure({ apiUrl: import.meta.env.VITE_API_URL ?? '' })

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 60_000,
      refetchOnWindowFocus: false,
      retry: (count, error) => !(error instanceof ApiError && error.status < 500) && count < 2,
    },
  },
})

// URL-Schema nach ADR-020 Kapitel 10
const router = createBrowserRouter([
  { path: '/', element: <RootRedirect /> },
  {
    path: '/:locale',
    element: <Layout />,
    children: [
      {
        element: <LocaleGuard />,
        children: [
          { index: true, element: <HomeRoute /> },
          { path: 'blog', element: <BlogRoute /> },
          { path: 'blog/:slug', element: <PostRoute /> },
          { path: 'category/:slug', element: <CategoryRoute /> },
          { path: ':slug', element: <PageRoute /> },
          { path: '*', element: <NotFound /> },
        ],
      },
    ],
  },
])

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
)
