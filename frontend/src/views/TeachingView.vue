<template>
  <div>
    <h3>智能教学</h3>
    <el-tabs v-model="mainTab">
      <el-tab-pane label="教学方案" name="lesson">
        <LessonPanel type="LESSON" />
      </el-tab-pane>
      <el-tab-pane label="训练方案" name="plan">
        <TrainingPlanPanel />
      </el-tab-pane>
      <el-tab-pane label="课后练习" name="exercise">
        <TeachingContentPanel type="EXERCISE" />
      </el-tab-pane>
      <el-tab-pane label="VR交互练习" name="vr">
        <VrPracticePanel />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import TeachingContentPanel from '../components/TeachingContentPanel.vue'
import LessonPanel from '../components/LessonPanel.vue'
import TrainingPlanPanel from '../components/TrainingPlanPanel.vue'
import VrPracticePanel from '../components/VrPracticePanel.vue'

const mainTab = ref('lesson')
</script>

