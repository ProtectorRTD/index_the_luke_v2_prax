package dev.indexpractice.lab;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.sql.DataSource;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.proxy.ParameterSetOperation;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wraps the application DataSource so that every statement is recorded in the current request trace.
 * The lab panel uses {@link RawDataSource} to run EXPLAIN without being traced itself.
 */
@Configuration
public class TracingDataSourceConfig {

    @Bean
    static BeanPostProcessor tracingDataSourcePostProcessor(ObjectProvider<TraceRecorder> recorder) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (!(bean instanceof DataSource ds) || !"dataSource".equals(beanName)) {
                    return bean;
                }
                RawDataSource.set(ds);
                return ProxyDataSourceBuilder.create(ds)
                        .name("shop")
                        .listener(new Listener(recorder))
                        .build();
            }
        };
    }

    private record Listener(ObjectProvider<TraceRecorder> recorder) implements QueryExecutionListener {
        @Override
        public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        }

        @Override
        public void afterQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
            TraceRecorder r = recorder.getIfAvailable();
            if (r == null) {
                return;
            }
            for (QueryInfo q : queryInfoList) {
                List<List<ParameterSetOperation>> sets = q.getParametersList();
                if (sets.isEmpty()) {
                    r.record(q.getQuery(), List.of(), execInfo.getElapsedTime(), execInfo.isSuccess());
                }
                for (List<ParameterSetOperation> set : sets) {
                    r.record(q.getQuery(), values(set), execInfo.getElapsedTime(), execInfo.isSuccess());
                }
            }
        }

        private static List<Object> values(List<ParameterSetOperation> set) {
            List<ParameterSetOperation> sorted = new ArrayList<>(set);
            sorted.sort(Comparator.comparingInt(op -> ((Number) op.getArgs()[0]).intValue()));
            List<Object> out = new ArrayList<>();
            for (ParameterSetOperation op : sorted) {
                Object[] args = op.getArgs();
                boolean isNull = op.getMethod().getName().equals("setNull");
                out.add(isNull || args.length < 2 ? null : args[1]);
            }
            return out;
        }
    }
}
